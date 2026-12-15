package com.bhc.bootfeet.controller;

import com.bhc.bootfeet.dto.AdminDashboardDto;
import com.bhc.bootfeet.dto.AdminRegistrationDto;
import com.bhc.bootfeet.dto.ParticipantUpdateRequest;
import com.bhc.bootfeet.entity.PaymentStatus;
import com.bhc.bootfeet.entity.Registration;
import com.bhc.bootfeet.entity.RegistrationSource;
import com.bhc.bootfeet.entity.Student;
import com.bhc.bootfeet.repository.ExamTestRepository;
import com.bhc.bootfeet.repository.QuestionBankRepository;
import com.bhc.bootfeet.repository.RegistrationEventRepository;
import com.bhc.bootfeet.repository.RegistrationRepository;
import com.bhc.bootfeet.repository.ResultRepository;
import com.bhc.bootfeet.repository.StudentRepository;
import com.bhc.bootfeet.repository.StudentVerificationRepository;
import com.bhc.bootfeet.service.EmailService;
import com.bhc.bootfeet.service.ExcelExportService;
import com.bhc.bootfeet.service.FileStorageService;
import com.bhc.bootfeet.service.GoogleSheetSyncService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
public class AdminRegistrationController {

    private final RegistrationRepository registrationRepository;
    private final RegistrationEventRepository registrationEventRepository;
    private final StudentRepository studentRepository;
    private final EmailService emailService;
    private final ExcelExportService excelExportService;
    private final FileStorageService fileStorageService;
    private final GoogleSheetSyncService googleSheetSyncService;
    private final StudentVerificationRepository verificationRepository;
    private final QuestionBankRepository questionBankRepository;
    private final ExamTestRepository examTestRepository;
    private final ResultRepository resultRepository;

    @Value("${app.upi.id:balabharathi617@okhdfcbank}")
    private String defaultUpiId;

    @Value("${app.upi.name:BOOTFEET MCA BHC}")
    private String defaultUpiName;

    public AdminRegistrationController(
            RegistrationRepository registrationRepository,
            RegistrationEventRepository registrationEventRepository,
            StudentRepository studentRepository,
            EmailService emailService,
            ExcelExportService excelExportService,
            FileStorageService fileStorageService,
            GoogleSheetSyncService googleSheetSyncService,
            StudentVerificationRepository verificationRepository,
            QuestionBankRepository questionBankRepository,
            ExamTestRepository examTestRepository,
            ResultRepository resultRepository) {
        this.registrationRepository = registrationRepository;
        this.registrationEventRepository = registrationEventRepository;
        this.studentRepository = studentRepository;
        this.emailService = emailService;
        this.excelExportService = excelExportService;
        this.fileStorageService = fileStorageService;
        this.googleSheetSyncService = googleSheetSyncService;
        this.verificationRepository = verificationRepository;
        this.questionBankRepository = questionBankRepository;
        this.examTestRepository = examTestRepository;
        this.resultRepository = resultRepository;
    }

    @GetMapping("/dashboard")
    @Transactional(readOnly = true)
    public AdminDashboardDto getDashboard() {
        List<AdminDashboardDto.EventCount> eventCounts = registrationEventRepository.countRegistrationsPerEvent().stream()
                .map(row -> new AdminDashboardDto.EventCount(
                        ((Number) row[0]).longValue(),
                        (String) row[1],
                        ((Number) row[2]).longValue()))
                .toList();

        return new AdminDashboardDto(
                registrationRepository.count(),
                registrationRepository.countByPaymentStatus(PaymentStatus.PAID),
                registrationRepository.countByPaymentStatus(PaymentStatus.FREE),
                registrationRepository.countByPaymentStatus(PaymentStatus.PENDING),
                registrationRepository.sumPaidRevenue(),
                eventCounts
        );
    }

    @GetMapping("/analytics")
    @Transactional(readOnly = true)
    public Map<String, Object> getAnalytics() {
        return Map.of(
                "approvedStudents", verificationRepository.countByAdminStatus("APPROVED"),
                "pendingApprovals", verificationRepository.countByAdminStatus("PENDING"),
                "pendingQuestionBanks", questionBankRepository.countByStatus("SUBMITTED_TO_ADMIN"),
                "approvedQuestionBanks", questionBankRepository.countByStatus("APPROVED"),
                "activeTests", examTestRepository.countByActiveTrue(),
                "totalResults", resultRepository.count()
        );
    }

    @GetMapping("/registrations")
    @Transactional(readOnly = true)
    public List<AdminRegistrationDto> listRegistrations(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) Long eventId,
            @RequestParam(required = false) RegistrationSource source,
            @RequestParam(required = false) PaymentStatus status) {
        return filterRegistrations(query, eventId, source, status).stream()
                .map(AdminRegistrationDto::fromEntity)
                .toList();
    }

    @PutMapping("/registrations/{id}")
    @Transactional
    public AdminRegistrationDto updateParticipant(
            @PathVariable Long id,
            @Valid @RequestBody ParticipantUpdateRequest req) {
        Registration reg = registrationRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Registration not found"));

        Student s = reg.getStudent();
        s.setName(req.name().trim());
        if (req.college() != null) {
            s.setCollege(req.college().trim());
        }
        s.setDepartment(req.department().trim());
        s.setYear(req.year().trim());
        s.setEmail(req.email().trim().toLowerCase());
        s.setPhone(req.phone().trim());
        studentRepository.save(s);

        return AdminRegistrationDto.fromEntity(reg);
    }

    @DeleteMapping("/registrations/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void deleteRegistration(@PathVariable Long id) {
        if (!registrationRepository.existsById(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Registration not found");
        }
        registrationRepository.deleteById(id);
    }

    @PostMapping("/registrations/{id}/resend-email")
    @Transactional(readOnly = true)
    public Map<String, String> resendEmail(@PathVariable Long id) {
        Registration reg = registrationRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Registration not found"));
        if (!emailService.isMailConfigured()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "MAIL_PASSWORD is not configured for " + emailService.getMailStatus().get("senderEmail")
            );
        }

        if (reg.getPaymentStatus() == PaymentStatus.PAID || reg.getPaymentStatus() == PaymentStatus.FREE) {
            emailService.sendConfirmationEmail(reg.getId());
            return Map.of("message", "Confirmation email queued for " + reg.getStudent().getEmail());
        }
        emailService.sendPaymentLinkEmail(reg.getId());
        return Map.of("message", "Payment link email queued for " + reg.getStudent().getEmail());
    }

    @GetMapping("/email/status")
    public Map<String, Object> getEmailStatus() {
        return emailService.getMailStatus();
    }

    @PostMapping("/email/broadcast")
    public Map<String, Object> broadcastEmail(@RequestBody Map<String, String> body) {
        return emailService.broadcastEmail(
                body.get("audience"),
                body.get("subject"),
                body.get("message")
        );
    }

    @PatchMapping("/registrations/{id}/approve")
    @Transactional
    public AdminRegistrationDto approvePayment(@PathVariable Long id) {
        Registration reg = registrationRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Registration not found"));
        reg.setPaymentStatus(PaymentStatus.PAID);
        if (reg.getPaymentMode() == null) {
            reg.setPaymentMode("UPI_MANUAL");
        }
        reg.setRejectionReason(null);
        reg.setPaidAt(java.time.LocalDateTime.now());
        Registration saved = registrationRepository.save(reg);
        if (!saved.isEmailSent()) {
            emailService.sendConfirmationEmail(saved.getId());
        }
        return AdminRegistrationDto.fromEntity(saved);
    }

    @PatchMapping("/registrations/{id}/reject")
    @Transactional
    public AdminRegistrationDto rejectPayment(
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, String> body) {
        Registration reg = registrationRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Registration not found"));
        reg.setPaymentStatus(PaymentStatus.REJECTED);
        String reason = body != null ? body.get("reason") : null;
        reg.setRejectionReason(reason != null && !reason.isBlank() ? reason.trim() : "UTR verification failed");
        return AdminRegistrationDto.fromEntity(registrationRepository.save(reg));
    }

    @PatchMapping("/registrations/{id}/mark-cash")
    @Transactional
    public AdminRegistrationDto markCashPaid(@PathVariable Long id) {
        Registration reg = registrationRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Registration not found"));
        reg.setPaymentMode("CASH");
        reg.setPaymentStatus(PaymentStatus.PAID);
        reg.setRejectionReason(null);
        reg.setPaidAt(java.time.LocalDateTime.now());
        Registration saved = registrationRepository.save(reg);
        if (!saved.isEmailSent()) {
            emailService.sendConfirmationEmail(saved.getId());
        }
        return AdminRegistrationDto.fromEntity(saved);
    }

    @PostMapping("/sync-google-sheet")
    public Map<String, Object> syncGoogleSheet() {
        return googleSheetSyncService.syncFromSheet();
    }

    @GetMapping("/payment-qr")
    public Map<String, String> getPaymentQr() {
        String url = fileStorageService.getUploadedQrUrl();
        return Map.of(
                "qrImageUrl", url != null ? url : "",
                "upiId", fileStorageService.getUpiId(defaultUpiId),
                "upiName", fileStorageService.getUpiName(defaultUpiName)
        );
    }

    @PutMapping("/payment-settings")
    public Map<String, String> updatePaymentSettings(@RequestBody Map<String, String> body) {
        String upiId = body.get("upiId");
        String upiName = body.get("upiName");
        fileStorageService.saveUpiSettings(upiId, upiName);
        return Map.of(
                "upiId", fileStorageService.getUpiId(defaultUpiId),
                "upiName", fileStorageService.getUpiName(defaultUpiName),
                "message", "UPI settings updated"
        );
    }

    @PostMapping(value = "/payment-qr", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, String> uploadPaymentQr(@RequestParam("file") MultipartFile file) {
        String url = fileStorageService.saveQrCode(file);
        return Map.of("qrImageUrl", url, "message", "UPI QR code updated");
    }

    @DeleteMapping("/payment-qr")
    public Map<String, String> deletePaymentQr() {
        fileStorageService.deleteQrCode();
        return Map.of("qrImageUrl", "", "message", "Custom QR removed; using auto-generated UPI QR");
    }

    @GetMapping("/registrations/export")
    @Transactional(readOnly = true)
    public ResponseEntity<byte[]> exportToExcel(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) Long eventId,
            @RequestParam(required = false) RegistrationSource source,
            @RequestParam(required = false) PaymentStatus status) throws IOException {
        List<Registration> filtered = filterRegistrations(query, eventId, source, status);
        byte[] bytes = excelExportService.exportRegistrations(filtered);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=bootfeet-registrations.xlsx")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(bytes);
    }

    private List<Registration> filterRegistrations(
            String query, Long eventId, RegistrationSource source, PaymentStatus status) {
        String q = (query != null && !query.isBlank()) ? query.trim().toLowerCase() : null;
        return registrationRepository.findAll().stream()
                .filter(r -> status == null || r.getPaymentStatus() == status)
                .filter(r -> source == null || r.getSource() == source)
                .filter(r -> eventId == null || r.getRegistrationEvents().stream()
                        .anyMatch(re -> re.getEvent().getId().equals(eventId)))
                .filter(r -> q == null
                        || r.getRegistrationCode().toLowerCase().contains(q)
                        || r.getStudent().getRegisterNo().toLowerCase().contains(q)
                        || r.getStudent().getName().toLowerCase().contains(q)
                        || r.getStudent().getEmail().toLowerCase().contains(q))
                .toList();
    }
}
