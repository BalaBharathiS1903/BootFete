package com.bhc.bootfeet.service;

import com.bhc.bootfeet.dto.AdminRegistrationDto;
import com.bhc.bootfeet.dto.PayLookupResponse;
import com.bhc.bootfeet.dto.RegistrationRequest;
import com.bhc.bootfeet.dto.RegistrationResponse;
import com.bhc.bootfeet.entity.*;
import com.bhc.bootfeet.repository.EventRepository;
import com.bhc.bootfeet.repository.RegistrationEventRepository;
import com.bhc.bootfeet.repository.RegistrationRepository;
import com.bhc.bootfeet.repository.StudentRepository;
import com.bhc.bootfeet.repository.StudentVerificationRepository;
import com.bhc.bootfeet.security.AuthenticatedUser;
import com.bhc.bootfeet.security.StudentAccessGuard;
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
import java.util.regex.Pattern;

@Service
public class RegistrationService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final Pattern UTR_PATTERN = Pattern.compile("^[A-Za-z0-9\\-]{6,40}$");

    private final StudentRepository studentRepository;
    private final EventRepository eventRepository;
    private final RegistrationRepository registrationRepository;
    private final RegistrationEventRepository registrationEventRepository;
    private final StudentVerificationRepository verificationRepository;
    private final StudentAccessGuard studentAccessGuard;
    private final EmailService emailService;
    private final FileStorageService fileStorageService;

    @Value("${app.upi.id:}")
    private String upiId;

    @Value("${app.upi.name:BOOTFETE MCA BHC}")
    private String upiName;

    public RegistrationService(
            StudentRepository studentRepository,
            EventRepository eventRepository,
            RegistrationRepository registrationRepository,
            RegistrationEventRepository registrationEventRepository,
            StudentVerificationRepository verificationRepository,
            StudentAccessGuard studentAccessGuard,
            EmailService emailService,
            FileStorageService fileStorageService) {
        this.studentRepository = studentRepository;
        this.eventRepository = eventRepository;
        this.registrationRepository = registrationRepository;
        this.registrationEventRepository = registrationEventRepository;
        this.verificationRepository = verificationRepository;
        this.studentAccessGuard = studentAccessGuard;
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

        for (Event event : events) {
            if (verificationRepository.findByRegistrationIdAndEventId(saved.getId(), event.getId()).isEmpty()) {
                StudentVerification sv = new StudentVerification();
                sv.setRegistration(saved);
                sv.setEvent(event);
                sv.setStudent(student);
                verificationRepository.save(sv);
            }
        }

        if (saved.getPaymentStatus() == PaymentStatus.FREE) {
            emailService.sendConfirmationEmail(saved.getId());
        } else if (source == RegistrationSource.GOOGLE_FORM) {
            emailService.sendPaymentLinkEmail(saved.getId());
        }

        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public PayLookupResponse lookupForPayment(String registrationCode) {
        if (registrationCode == null || registrationCode.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Registration code is required");
        }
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

        boolean hasScreenshot = reg.getPaymentScreenshotUrl() != null && !reg.getPaymentScreenshotUrl().isBlank();
        return new PayLookupResponse(
                reg.getRegistrationCode(),
                reg.getStudent().getRegisterNo(),
                reg.getPaymentStatus(),
                reg.getTotalAmount(),
                fileStorageService.getUpiId(upiId),
                fileStorageService.getUpiName(upiName),
                fileStorageService.getUploadedQrUrl(),
                maskUtr(reg.getUtrNumber()),
                hasScreenshot,
                null,
                reg.getRejectionReason(),
                summaries
        );
    }

    @Transactional
    public RegistrationResponse submitManualUtr(String registrationCode, String utrNumber, MultipartFile screenshot) {
        if (registrationCode == null || registrationCode.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Registration code is required");
        }
        String cleanUtr = utrNumber != null ? utrNumber.trim() : "";
        if (!UTR_PATTERN.matcher(cleanUtr).matches()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Please enter a valid UTR / transaction reference number (6-40 alphanumeric characters)"
            );
        }

        Registration reg = registrationRepository.findByRegistrationCodeForUpdate(registrationCode.trim().toUpperCase())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Registration not found"));

        if (reg.getPaymentStatus() == PaymentStatus.PAID || reg.getPaymentStatus() == PaymentStatus.FREE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Registration is already paid");
        }
        if (registrationRepository.existsByUtrNumberIgnoreCaseAndIdNot(cleanUtr, reg.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This UTR number is already associated with another registration");
        }

        if (screenshot != null && !screenshot.isEmpty()) {
            String storedRef = fileStorageService.saveScreenshot(reg.getRegistrationCode(), screenshot);
            reg.setPaymentScreenshotUrl(storedRef);
        } else if (reg.getPaymentScreenshotUrl() == null || reg.getPaymentScreenshotUrl().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please upload your payment screenshot");
        }

        reg.setPaymentMode("UPI_MANUAL");
        reg.setUtrNumber(cleanUtr);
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

    @Transactional(readOnly = true)
    public List<AdminRegistrationDto> getStudentRegistrations(AuthenticatedUser principal) {
        Student student = studentAccessGuard.requireStudent(principal);
        return registrationRepository.findByStudentIdOrderByCreatedAtDesc(student.getId()).stream()
                .map(r -> {
                    String screenshotUrl = (r.getPaymentScreenshotUrl() != null && !r.getPaymentScreenshotUrl().isBlank())
                            ? "/api/student/registrations/" + r.getId() + "/screenshot"
                            : null;
                    return new AdminRegistrationDto(
                            r.getId(),
                            r.getRegistrationCode(),
                            student.getRegisterNo(),
                            student.getName(),
                            student.getCollege(),
                            student.getDepartment(),
                            student.getYear(),
                            student.getEmail(),
                            student.getPhone(),
                            r.getRegistrationEvents().stream().map(re -> re.getEvent().getTitle()).toList(),
                            r.getTotalAmount(),
                            r.getSource(),
                            r.getPaymentStatus(),
                            r.getPaymentMode(),
                            r.getUtrNumber(),
                            screenshotUrl,
                            r.getRejectionReason(),
                            r.getRazorpayPaymentId(),
                            r.isEmailSent(),
                            r.getCreatedAt(),
                            r.getPaidAt()
                    );
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public FileStorageService.StoredImage loadStudentScreenshot(AuthenticatedUser principal, Long registrationId) {
        Student student = studentAccessGuard.requireStudent(principal);
        Registration reg = registrationRepository.findById(registrationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Registration not found"));
        if (!reg.getStudent().getId().equals(student.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You do not own this payment record");
        }
        return fileStorageService.loadScreenshot(reg.getPaymentScreenshotUrl());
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
                maskUtr(reg.getUtrNumber()),
                reg.getRejectionReason(),
                summaries
        );
    }

    private String maskUtr(String utr) {
        if (utr == null || utr.isBlank()) return null;
        String t = utr.trim();
        if (t.length() <= 4) return "****";
        return "****" + t.substring(t.length() - 4);
    }

    private String generateUniqueCode() {
        String code;
        do {
            StringBuilder suffix = new StringBuilder(8);
            for (int i = 0; i < 8; i++) {
                suffix.append(CODE_CHARS.charAt(RANDOM.nextInt(CODE_CHARS.length())));
            }
            code = "BF-2027-" + suffix;
        } while (registrationRepository.findByRegistrationCode(code).isPresent());
        return code;
    }
}
