package com.bhc.bootfeet.service;

import com.bhc.bootfeet.dto.PayLookupResponse;
import com.bhc.bootfeet.dto.RegistrationRequest;
import com.bhc.bootfeet.dto.RegistrationResponse;
import com.bhc.bootfeet.entity.*;
import com.bhc.bootfeet.repository.EventRepository;
import com.bhc.bootfeet.repository.RegistrationEventRepository;
import com.bhc.bootfeet.repository.RegistrationRepository;
import com.bhc.bootfeet.repository.StudentRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class RegistrationService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final StudentRepository studentRepository;
    private final EventRepository eventRepository;
    private final RegistrationRepository registrationRepository;
    private final RegistrationEventRepository registrationEventRepository;
    private final EmailService emailService;
    private final FileStorageService fileStorageService;

    @Value("${app.upi.id:balabharathi617@okhdfcbank}")
    private String upiId;

    @Value("${app.upi.name:BOOTFEET MCA BHC}")
    private String upiName;

    public RegistrationService(
            StudentRepository studentRepository,
            EventRepository eventRepository,
            RegistrationRepository registrationRepository,
            RegistrationEventRepository registrationEventRepository,
            EmailService emailService,
            FileStorageService fileStorageService) {
        this.studentRepository = studentRepository;
        this.eventRepository = eventRepository;
        this.registrationRepository = registrationRepository;
        this.registrationEventRepository = registrationEventRepository;
        this.emailService = emailService;
        this.fileStorageService = fileStorageService;
    }

    @Transactional
    public RegistrationResponse register(RegistrationRequest req, RegistrationSource source) {
        String regNo = req.registerNo().trim().toUpperCase();

        Student student = studentRepository.findByRegisterNoIgnoreCase(regNo)
                .orElseGet(Student::new);
        student.setRegisterNo(regNo);
        student.setName(req.name().trim());
        student.setCollege(req.college().trim());
        student.setDepartment(req.department().trim());
        student.setYear(req.year().trim());
        student.setEmail(req.email().trim().toLowerCase());
        student.setPhone(req.phone().trim());
        student = studentRepository.save(student);

        List<Long> uniqueEventIds = req.eventIds().stream().distinct().toList();
        List<Event> events = eventRepository.findAllById(uniqueEventIds);
        if (events.size() != uniqueEventIds.size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "One or more selected events do not exist");
        }

        for (Event event : events) {
            if (!event.isOpen()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Registration is closed for: " + event.getTitle());
            }
            if (registrationEventRepository.existsByStudentIdAndEventId(student.getId(), event.getId())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Already registered for: " + event.getTitle());
            }
        }

        BigDecimal total = events.stream()
                .map(Event::getFee)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Registration registration = new Registration();
        registration.setRegistrationCode(generateUniqueCode());
        registration.setStudent(student);
        registration.setTotalAmount(total);
        registration.setSource(source);

        if (total.compareTo(BigDecimal.ZERO) == 0) {
            registration.setPaymentStatus(PaymentStatus.FREE);
            registration.setPaymentMode("FREE");
            registration.setPaidAt(LocalDateTime.now());
        } else {
            registration.setPaymentStatus(PaymentStatus.PENDING);
        }

        for (Event event : events) {
            RegistrationEvent re = new RegistrationEvent();
            re.setEvent(event);
            re.setStudent(student);
            re.setFeeSnapshot(event.getFee());
            registration.addRegistrationEvent(re);
        }

        Registration saved = registrationRepository.save(registration);

        if (saved.getPaymentStatus() == PaymentStatus.FREE) {
            emailService.sendConfirmationEmail(saved.getId());
        } else if (source == RegistrationSource.GOOGLE_FORM) {
            emailService.sendPaymentLinkEmail(saved.getId());
        }

        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public PayLookupResponse lookupForPayment(String registrationCode) {
        Registration reg = registrationRepository.findByRegistrationCode(registrationCode.trim().toUpperCase())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Registration not found"));

        List<RegistrationResponse.EventSummary> summaries = reg.getRegistrationEvents().stream()
                .map(re -> {
                    Event e = re.getEvent();
                    return new RegistrationResponse.EventSummary(
                            e.getId(), e.getTitle(), e.getEventDate().toString(),
                            e.getEventTime(), e.getVenue(), re.getFeeSnapshot());
                })
                .toList();

        return new PayLookupResponse(
                reg.getRegistrationCode(),
                reg.getStudent().getRegisterNo(),
                reg.getPaymentStatus(),
                reg.getTotalAmount(),
                fileStorageService.getUpiId(upiId),
                fileStorageService.getUpiName(upiName),
                fileStorageService.getUploadedQrUrl(),
                reg.getUtrNumber(),
                reg.getPaymentScreenshotUrl(),
                reg.getRejectionReason(),
                summaries
        );
    }

    @Transactional
    public RegistrationResponse submitManualUtr(String registrationCode, String utrNumber, MultipartFile screenshot) {
        if (utrNumber == null || utrNumber.trim().length() < 6) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please enter a valid UTR / transaction reference number");
        }
        Registration reg = registrationRepository.findByRegistrationCode(registrationCode.trim().toUpperCase())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Registration not found"));

        if (reg.getPaymentStatus() == PaymentStatus.PAID || reg.getPaymentStatus() == PaymentStatus.FREE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Registration is already paid");
        }

        if (screenshot != null && !screenshot.isEmpty()) {
            String screenshotUrl = fileStorageService.saveScreenshot(reg.getRegistrationCode(), screenshot);
            reg.setPaymentScreenshotUrl(screenshotUrl);
        } else if (reg.getPaymentScreenshotUrl() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please upload your payment screenshot");
        }

        reg.setPaymentMode("UPI_MANUAL");
        reg.setUtrNumber(utrNumber.trim());
        reg.setPaymentStatus(PaymentStatus.PENDING);
        reg.setRejectionReason(null);
        return toResponse(registrationRepository.save(reg));
    }

    @Transactional(readOnly = true)
    public List<RegistrationResponse> getHistoryByEmail(String email) {
        return registrationRepository.findByStudentEmailIgnoreCaseOrderByCreatedAtDesc(email.trim())
                .stream()
                .map(this::toResponse)
                .toList();
    }

    public RegistrationResponse toResponse(Registration reg) {
        List<RegistrationResponse.EventSummary> summaries = reg.getRegistrationEvents().stream()
                .map(re -> {
                    Event e = re.getEvent();
                    return new RegistrationResponse.EventSummary(
                            e.getId(), e.getTitle(), e.getEventDate().toString(),
                            e.getEventTime(), e.getVenue(), re.getFeeSnapshot());
                })
                .toList();
        return new RegistrationResponse(
                reg.getRegistrationCode(),
                reg.getPaymentStatus(),
                reg.getTotalAmount(),
                reg.getUtrNumber(),
                reg.getRejectionReason(),
                summaries
        );
    }

    private String generateUniqueCode() {
        String code;
        do {
            int num = 1000 + RANDOM.nextInt(9000);
            code = "BF-2027-" + num;
        } while (registrationRepository.findByRegistrationCode(code).isPresent());
        return code;
    }
}
