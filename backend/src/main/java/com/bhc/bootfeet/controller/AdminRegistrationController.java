package com.bhc.bootfeet.controller;

import com.bhc.bootfeet.dto.AdminDashboardDto;
import com.bhc.bootfeet.dto.AdminRegistrationDto;
import com.bhc.bootfeet.dto.ParticipantUpdateRequest;
import com.bhc.bootfeet.entity.PaymentStatus;
import com.bhc.bootfeet.entity.Registration;
import com.bhc.bootfeet.entity.RegistrationSource;
import com.bhc.bootfeet.entity.Student;
import com.bhc.bootfeet.entity.User;
import com.bhc.bootfeet.repository.ExamTestRepository;
import com.bhc.bootfeet.repository.QuestionBankRepository;
import com.bhc.bootfeet.repository.RegistrationEventRepository;
import com.bhc.bootfeet.repository.RegistrationRepository;
import com.bhc.bootfeet.repository.ResultRepository;
import com.bhc.bootfeet.repository.StudentRepository;
import com.bhc.bootfeet.repository.StudentVerificationRepository;
import com.bhc.bootfeet.repository.UserRepository;
import com.bhc.bootfeet.security.AuthenticatedUser;
import com.bhc.bootfeet.service.AuditService;
import com.bhc.bootfeet.service.EmailService;
import com.bhc.bootfeet.service.ExcelExportService;
import com.bhc.bootfeet.service.FileStorageService;
import com.bhc.bootfeet.service.GoogleSheetSyncService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminRegistrationController {

    public record BroadcastEmailRequest(
            String audience,
            @NotBlank(message = "Subject is required") String subject,
            @NotBlank(message = "Message body is required") String message
    ) {}

    public record PaymentSettingsRequest(
            @NotBlank(message = "UPI ID is required") String upiId,
            String upiName
    ) {}

    private final RegistrationRepository registrationRepository;
    private final RegistrationEventRepository registrationEventRepository;
    private final StudentRepository studentRepository;
    private final UserRepository userRepository;
    private final EmailService emailService;
    private final ExcelExportService excelExportService;
    private final FileStorageService fileStorageService;
    private final GoogleSheetSyncService googleSheetSyncService;
    private final StudentVerificationRepository verificationRepository;
    private final QuestionBankRepository questionBankRepository;
    private final ExamTestRepository examTestRepository;
    private final ResultRepository resultRepository;
    private final AuditService auditService;

    @Value("${app.upi.id:}")
    private String defaultUpiId;

    @Value("${app.upi.name:BOOTFETE MCA BHC}")
    private String defaultUpiName;

    public AdminRegistrationController(
            RegistrationRepository registrationRepository,
            RegistrationEventRepository registrationEventRepository,
            StudentRepository studentRepository,
            UserRepository userRepository,
            EmailService emailService,
            ExcelExportService excelExportService,
            FileStorageService fileStorageService,
            GoogleSheetSyncService googleSheetSyncService,
            StudentVerificationRepository verificationRepository,
            QuestionBankRepository questionBankRepository,
            ExamTestRepository examTestRepository,
            ResultRepository resultRepository,
            AuditService auditService) {
        this.registrationRepository = registrationRepository;
        this.registrationEventRepository = registrationEventRepository;
        this.studentRepository = studentRepository;
        this.userRepository = userRepository;
        this.emailService = emailService;
        this.excelExportService = excelExportService;
        this.fileStorageService = fileStorageService;
        this.googleSheetSyncService = googleSheetSyncService;
        this.verificationRepository = verificationRepository;
        this.questionBankRepository = questionBankRepository;
        this.examTestRepository = examTestRepository;
        this.resultRepository = resultRepository;
        this.auditService = auditService;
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
        String q = (query != null && !query.isBlank()) ? query.trim() : null;
        return registrationRepository.findFilteredRegistrations(q, eventId, source, status).stream()
                .map(AdminRegistrationDto::fromEntity)
                .toList();
    }

    @GetMapping("/registrations/paged")
    @Transactional(readOnly = true)
    public Page<AdminRegistrationDto> listRegistrationsPaged(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) Long eventId,
            @RequestParam(required = false) RegistrationSource source,
            @RequestParam(required = false) PaymentStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        Pageable pageable = PageRequest.of(safePage, safeSize);
        String q = (query != null && !query.isBlank()) ? query.trim() : null;
        Page<Long> idPage = registrationRepository.findFilteredRegistrationIds(q, eventId, source, status, pageable);
        List<AdminRegistrationDto> content = idPage.isEmpty()
                ? List.of()
                : registrationRepository.findAllByIdInWithDetails(idPage.getContent()).stream()
                        .map(AdminRegistrationDto::fromEntity)
                        .toList();
        return new PageImpl<>(content, pageable, idPage.getTotalElements());
    }

    @GetMapping("/registrations/{id}/screenshot")
    @Transactional(readOnly = true)
    public ResponseEntity<byte[]> getRegistrationScreenshot(@PathVariable Long id) {
        Registration reg = registrationRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Registration not found"));
        FileStorageService.StoredImage img = fileStorageService.loadScreenshot(reg.getPaymentScreenshotUrl());
        return ResponseEntity.ok()
                .contentType(img.mediaType())
                .cacheControl(CacheControl.noStore())
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + img.filename() + "\"")
                .body(img.bytes());
    }

    @PutMapping("/registrations/{id}")
    @Transactional
    public AdminRegistrationDto updateParticipant(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable Long id,
            @Valid @RequestBody ParticipantUpdateRequest req) {
        Registration reg = registrationRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Registration not found"));

        Student s = reg.getStudent();
        String newEmail = req.email().trim().toLowerCase();
        User linkedUser = s.getUser();
        if (linkedUser != null && !newEmail.equalsIgnoreCase(linkedUser.getEmail())) {
            if (userRepository.existsByEmailIgnoreCase(newEmail)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already belongs to another user account");
            }
            linkedUser.setEmail(newEmail);
            userRepository.save(linkedUser);
        }

        s.setName(req.name().trim());
        if (req.college() != null) {
            s.setCollege(req.college().trim());
        }
        s.setDepartment(req.department().trim());
        s.setYear(req.year().trim());
        s.setEmail(newEmail);
        s.setPhone(req.phone().trim());
        studentRepository.save(s);

        auditService.log(admin != null ? admin.userId() : null, "ADMIN", "PARTICIPANT_UPDATED", "REGISTRATION", String.valueOf(id), reg.getRegistrationCode());
        return AdminRegistrationDto.fromEntity(reg);
    }

    @DeleteMapping("/registrations/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void deleteRegistration(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable Long id) {
        Registration reg = registrationRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Registration not found"));
        String code = reg.getRegistrationCode();
        registrationRepository.delete(reg);
        auditService.log(admin != null ? admin.userId() : null, "ADMIN", "REGISTRATION_DELETED", "REGISTRATION", String.valueOf(id), code);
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
    public Map<String, Object> broadcastEmail(@Valid @RequestBody BroadcastEmailRequest body) {
        return emailService.broadcastEmail(body.audience(), body.subject(), body.message());
    }

    @PatchMapping("/registrations/{id}/approve")
    @Transactional
    public AdminRegistrationDto approvePayment(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable Long id) {
        Registration reg = registrationRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Registration not found"));
        if (reg.getPaymentStatus() == PaymentStatus.FREE) {
            return AdminRegistrationDto.fromEntity(reg);
        }
        if (reg.getPaymentStatus() != PaymentStatus.PAID) {
            reg.setPaymentStatus(PaymentStatus.PAID);
            if (reg.getPaymentMode() == null) {
                reg.setPaymentMode("UPI_MANUAL");
            }
            reg.setRejectionReason(null);
            reg.setPaidAt(java.time.LocalDateTime.now());
            reg = registrationRepository.save(reg);
            auditService.log(admin != null ? admin.userId() : null, "ADMIN", "PAYMENT_APPROVED", "REGISTRATION", String.valueOf(id), reg.getRegistrationCode());
        }
        if (!reg.isEmailSent()) {
            emailService.sendConfirmationEmail(reg.getId());
        }
        return AdminRegistrationDto.fromEntity(reg);
    }

    @PatchMapping("/registrations/{id}/reject")
    @Transactional
    public AdminRegistrationDto rejectPayment(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, String> body) {
        Registration reg = registrationRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Registration not found"));
        if (reg.getPaymentStatus() == PaymentStatus.FREE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot reject a FREE registration");
        }
        reg.setPaymentStatus(PaymentStatus.REJECTED);
        String reason = body != null ? body.get("reason") : null;
        String cleanReason = (reason != null && !reason.isBlank()) ? reason.trim() : "UTR verification failed";
        reg.setRejectionReason(cleanReason);
        Registration saved = registrationRepository.save(reg);
        auditService.log(admin != null ? admin.userId() : null, "ADMIN", "PAYMENT_REJECTED", "REGISTRATION", String.valueOf(id), cleanReason);
        return AdminRegistrationDto.fromEntity(saved);
    }

    @PatchMapping("/registrations/{id}/mark-cash")
    @Transactional
    public AdminRegistrationDto markCashPaid(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable Long id) {
        Registration reg = registrationRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Registration not found"));
        if (reg.getPaymentStatus() == PaymentStatus.FREE) {
            return AdminRegistrationDto.fromEntity(reg);
        }
        if (reg.getPaymentStatus() != PaymentStatus.PAID) {
            reg.setPaymentMode("CASH");
            reg.setPaymentStatus(PaymentStatus.PAID);
            reg.setRejectionReason(null);
            reg.setPaidAt(java.time.LocalDateTime.now());
            reg = registrationRepository.save(reg);
            auditService.log(admin != null ? admin.userId() : null, "ADMIN", "PAYMENT_MARKED_CASH", "REGISTRATION", String.valueOf(id), reg.getRegistrationCode());
        }
        if (!reg.isEmailSent()) {
            emailService.sendConfirmationEmail(reg.getId());
        }
        return AdminRegistrationDto.fromEntity(reg);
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
    public Map<String, String> updatePaymentSettings(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @Valid @RequestBody PaymentSettingsRequest body) {
        fileStorageService.saveUpiSettings(body.upiId(), body.upiName());
        auditService.log(admin != null ? admin.userId() : null, "ADMIN", "UPI_SETTINGS_UPDATED", "SETTINGS", "upi", body.upiId().trim());
        return Map.of(
                "upiId", fileStorageService.getUpiId(defaultUpiId),
                "upiName", fileStorageService.getUpiName(defaultUpiName),
                "message", "UPI settings updated"
        );
    }

    @PostMapping(value = "/payment-qr", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, String> uploadPaymentQr(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @RequestParam("file") MultipartFile file) {
        String url = fileStorageService.saveQrCode(file);
        auditService.log(admin != null ? admin.userId() : null, "ADMIN", "PAYMENT_QR_UPLOADED", "SETTINGS", "qr", "Custom QR uploaded");
        return Map.of("qrImageUrl", url, "message", "UPI QR code updated");
    }

    @DeleteMapping("/payment-qr")
    public Map<String, String> deletePaymentQr(@AuthenticationPrincipal AuthenticatedUser admin) {
        fileStorageService.deleteQrCode();
        auditService.log(admin != null ? admin.userId() : null, "ADMIN", "PAYMENT_QR_DELETED", "SETTINGS", "qr", "Custom QR removed");
        return Map.of("qrImageUrl", "", "message", "Custom QR removed; using auto-generated UPI QR");
    }

    @GetMapping("/registrations/export")
    @Transactional(readOnly = true)
    public ResponseEntity<byte[]> exportToExcel(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) Long eventId,
            @RequestParam(required = false) RegistrationSource source,
            @RequestParam(required = false) PaymentStatus status) throws IOException {
        String q = (query != null && !query.isBlank()) ? query.trim() : null;
        List<Registration> filtered = registrationRepository.findFilteredRegistrations(q, eventId, source, status);
        byte[] bytes = excelExportService.exportRegistrations(filtered);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=bootfeet-registrations.xlsx")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(bytes);
    }
}
