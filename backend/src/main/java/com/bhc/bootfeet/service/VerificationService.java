package com.bhc.bootfeet.service;

import com.bhc.bootfeet.dto.VerificationDto;
import com.bhc.bootfeet.entity.*;
import com.bhc.bootfeet.repository.*;
import com.bhc.bootfeet.security.AuthenticatedUser;
import com.bhc.bootfeet.security.EventAccessGuard;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class VerificationService {

    private static final String TEMP_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789@#";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final StudentVerificationRepository verificationRepository;
    private final ApprovalMessageRepository messageRepository;
    private final RegistrationEventRepository registrationEventRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final StudentRepository studentRepository;
    private final NotificationRepository notificationRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final AuditService auditService;
    private final EventAccessGuard eventAccessGuard;

    public VerificationService(
            StudentVerificationRepository verificationRepository,
            ApprovalMessageRepository messageRepository,
            RegistrationEventRepository registrationEventRepository,
            UserRepository userRepository,
            RoleRepository roleRepository,
            StudentRepository studentRepository,
            NotificationRepository notificationRepository,
            PasswordEncoder passwordEncoder,
            EmailService emailService,
            AuditService auditService,
            EventAccessGuard eventAccessGuard) {
        this.verificationRepository = verificationRepository;
        this.messageRepository = messageRepository;
        this.registrationEventRepository = registrationEventRepository;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.studentRepository = studentRepository;
        this.notificationRepository = notificationRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
        this.auditService = auditService;
        this.eventAccessGuard = eventAccessGuard;
    }

    @Transactional
    public void ensureVerificationsSynced() {
        List<RegistrationEvent> missing = registrationEventRepository.findUnverifiedRegistrationEvents();
        if (missing.isEmpty()) {
            return;
        }
        List<StudentVerification> toCreate = new ArrayList<>(missing.size());
        for (RegistrationEvent re : missing) {
            StudentVerification sv = new StudentVerification();
            sv.setRegistration(re.getRegistration());
            sv.setEvent(re.getEvent());
            sv.setStudent(re.getStudent());
            toCreate.add(sv);
        }
        try {
            verificationRepository.saveAll(toCreate);
        } catch (DataIntegrityViolationException ignored) {
            // Another concurrent request may have created one of the records
        }
    }

    @Transactional
    public List<VerificationDto.VerificationItem> listForTeamLead(AuthenticatedUser principal, Long eventId) {
        ensureVerificationsSynced();
        List<Long> allowed = eventAccessGuard.getAssignedEventIds(principal);
        if (allowed.isEmpty()) return List.of();

        List<StudentVerification> items;
        if (eventId != null) {
            eventAccessGuard.assertEventAccess(principal, eventId);
            items = verificationRepository.findByEventIdOrderByCreatedAtDesc(eventId);
        } else {
            items = verificationRepository.findByEventIdInOrderByCreatedAtDesc(allowed);
        }
        return items.stream().map(this::toDto).toList();
    }

    @Transactional
    public List<VerificationDto.VerificationItem> listForAdmin(Long eventId, String teamLeadStatus, String adminStatus) {
        ensureVerificationsSynced();
        String tlFilter = (teamLeadStatus != null && !teamLeadStatus.isBlank()) ? teamLeadStatus.trim() : null;
        String adFilter = (adminStatus != null && !adminStatus.isBlank()) ? adminStatus.trim() : null;
        return verificationRepository.findFilteredForAdmin(eventId, tlFilter, adFilter).stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional
    public VerificationDto.VerificationItem teamLeadVerify(AuthenticatedUser principal, Long id, String notes) {
        StudentVerification sv = findOrThrow(id);
        eventAccessGuard.assertEventAccess(principal, sv.getEvent().getId());
        TeamLead tl = eventAccessGuard.requireTeamLead(principal);

        sv.setTeamLead(tl);
        sv.setTeamLeadStatus("VERIFIED");
        sv.setTeamLeadNotes(notes != null ? notes.trim() : null);
        sv.setVerifiedAt(LocalDateTime.now());
        sv = verificationRepository.save(sv);

        auditService.log(principal.userId(), "TEAM_LEAD", "VERIFICATION_VERIFIED", "STUDENT_VERIFICATION", String.valueOf(id), "Event " + sv.getEvent().getTitle());
        return toDto(sv);
    }

    @Transactional
    public VerificationDto.VerificationItem teamLeadReject(AuthenticatedUser principal, Long id, String reason) {
        if (reason == null || reason.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Rejection reason is required");
        }
        StudentVerification sv = findOrThrow(id);
        eventAccessGuard.assertEventAccess(principal, sv.getEvent().getId());
        TeamLead tl = eventAccessGuard.requireTeamLead(principal);

        sv.setTeamLead(tl);
        sv.setTeamLeadStatus("REJECTED");
        sv.setTeamLeadNotes(reason.trim());
        sv.setVerifiedAt(LocalDateTime.now());
        sv = verificationRepository.save(sv);

        auditService.log(principal.userId(), "TEAM_LEAD", "VERIFICATION_REJECTED", "STUDENT_VERIFICATION", String.valueOf(id), reason.trim());
        return toDto(sv);
    }

    @Transactional
    public VerificationDto.VerificationItem teamLeadForward(AuthenticatedUser principal, Long id, String notes) {
        StudentVerification sv = findOrThrow(id);
        eventAccessGuard.assertEventAccess(principal, sv.getEvent().getId());
        TeamLead tl = eventAccessGuard.requireTeamLead(principal);

        sv.setTeamLead(tl);
        sv.setTeamLeadStatus("FORWARDED_TO_ADMIN");
        if (notes != null && !notes.isBlank()) {
            sv.setTeamLeadNotes(notes.trim());
            saveMessageInternal(sv, tl.getUser(), "TEAM_LEAD", notes.trim());
        }
        if (sv.getVerifiedAt() == null) {
            sv.setVerifiedAt(LocalDateTime.now());
        }
        sv = verificationRepository.save(sv);

        auditService.log(principal.userId(), "TEAM_LEAD", "VERIFICATION_FORWARDED", "STUDENT_VERIFICATION", String.valueOf(id), "Forwarded to Admin");
        return toDto(sv);
    }

    @Transactional
    public Map<String, Object> adminApprove(AuthenticatedUser admin, Long id, String notes) {
        requireAdmin(admin);
        StudentVerification sv = findOrThrow(id);
        sv.setAdminStatus("APPROVED");
        sv.setAdminNotes(notes != null ? notes.trim() : null);
        sv.setApprovedAt(LocalDateTime.now());
        sv = verificationRepository.save(sv);

        Student student = sv.getStudent();
        String tempPassword = null;
        User portalUser = student.getUser();
        boolean newlyProvisioned = false;

        if (portalUser == null) {
            Optional<User> existingByEmail = userRepository.findByEmailIgnoreCase(student.getEmail());
            if (existingByEmail.isPresent()) {
                User existing = existingByEmail.get();
                if (existing.getRole().getName() != RoleName.STUDENT) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already belongs to a staff/admin account: " + student.getEmail());
                }
                portalUser = existing;
                student.setUser(portalUser);
                studentRepository.save(student);
            } else {
                Role studentRole = roleRepository.findByName(RoleName.STUDENT)
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "STUDENT role missing"));
                tempPassword = generateTempPassword();
                String username = generateUniqueStudentUsername(student.getRegisterNo());

                portalUser = new User();
                portalUser.setUsername(username);
                portalUser.setEmail(student.getEmail().trim().toLowerCase());
                portalUser.setPasswordHash(passwordEncoder.encode(tempPassword));
                portalUser.setRole(studentRole);
                portalUser.setActive(true);
                portalUser.setMustChangePassword(false);
                portalUser.setOtpConsumed(false);
                portalUser = userRepository.save(portalUser);

                student.setUser(portalUser);
                studentRepository.save(student);
                newlyProvisioned = true;
            }
        }

        Notification notif = new Notification();
        notif.setUser(portalUser);
        notif.setTitle("Event Access Approved: " + sv.getEvent().getTitle());
        notif.setMessage("You are approved for " + sv.getEvent().getTitle() + ". You can now access tests in the Student Portal.");
        notificationRepository.save(notif);

        boolean emailSent = false;
        String emailError = null;
        if (newlyProvisioned && tempPassword != null) {
            emailError = emailService.sendStudentPortalCredentialsSync(
                    student.getEmail(),
                    student.getName(),
                    sv.getEvent().getTitle(),
                    portalUser.getUsername(),
                    tempPassword
            );
            emailSent = (emailError == null);
        }

        auditService.log(
                admin.userId(), "ADMIN",
                "STUDENT_APPROVED", "STUDENT_VERIFICATION", String.valueOf(id),
                "Approved student " + student.getRegisterNo() + " for " + sv.getEvent().getTitle()
        );

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("verification", toDto(sv));
        result.put("portalUsername", portalUser.getUsername());
        result.put("newlyProvisioned", newlyProvisioned);
        result.put("emailSent", emailSent);
        if (emailError != null) {
            result.put("emailError", emailError);
        }
        return result;
    }

    @Transactional
    public Map<String, Object> resendCredentials(AuthenticatedUser admin, Long id) {
        requireAdmin(admin);
        StudentVerification sv = findOrThrow(id);
        if (!"APPROVED".equalsIgnoreCase(sv.getAdminStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Approve the student first before resending credentials");
        }
        Student student = sv.getStudent();
        User portalUser = student.getUser();
        if (portalUser == null) {
            return adminApprove(admin, id, sv.getAdminNotes());
        }

        String tempPassword = generateTempPassword();
        portalUser.setPasswordHash(passwordEncoder.encode(tempPassword));
        portalUser.setMustChangePassword(false);
        portalUser.setOtpConsumed(false);
        portalUser.setTokenVersion(portalUser.getTokenVersion() + 1);
        userRepository.save(portalUser);

        String emailError = emailService.sendStudentPortalCredentialsSync(
                student.getEmail(),
                student.getName(),
                sv.getEvent().getTitle(),
                portalUser.getUsername(),
                tempPassword
        );
        boolean emailSent = (emailError == null);

        auditService.log(
                admin.userId(), "ADMIN",
                "CREDENTIALS_RESENT", "STUDENT_VERIFICATION", String.valueOf(id),
                "Resent credentials to " + student.getEmail() + " (sent=" + emailSent + ")"
        );

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("portalUsername", portalUser.getUsername());
        result.put("email", student.getEmail());
        result.put("emailSent", emailSent);
        if (emailError != null) {
            result.put("emailError", emailError);
        }
        return result;
    }

    @Transactional
    public VerificationDto.VerificationItem adminReject(AuthenticatedUser admin, Long id, String reason) {
        requireAdmin(admin);
        if (reason == null || reason.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Rejection reason is required");
        }
        StudentVerification sv = findOrThrow(id);
        sv.setAdminStatus("REJECTED");
        sv.setAdminNotes(reason.trim());
        sv = verificationRepository.save(sv);

        auditService.log(admin.userId(), "ADMIN", "ADMIN_VERIFICATION_REJECTED", "STUDENT_VERIFICATION", String.valueOf(id), reason.trim());
        return toDto(sv);
    }

    @Transactional(readOnly = true)
    public List<VerificationDto.MessageItem> getMessages(AuthenticatedUser principal, Long verificationId) {
        StudentVerification sv = findOrThrow(verificationId);
        authorizeMessageParticipant(principal, sv);
        return messageRepository.findByVerificationIdOrderByCreatedAtAsc(verificationId).stream()
                .map(m -> new VerificationDto.MessageItem(
                        m.getId(),
                        m.getSender().getId(),
                        m.getSender().getUsername(),
                        m.getSenderRole(),
                        m.getMessage(),
                        m.getCreatedAt()
                ))
                .toList();
    }

    @Transactional
    public VerificationDto.MessageItem postMessage(AuthenticatedUser principal, Long verificationId, String text) {
        if (text == null || text.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Message cannot be empty");
        }
        StudentVerification sv = findOrThrow(verificationId);
        authorizeMessageParticipant(principal, sv);
        User sender = userRepository.findById(principal.userId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        ApprovalMessage saved = saveMessageInternal(sv, sender, principal.role(), text.trim());
        return new VerificationDto.MessageItem(
                saved.getId(), sender.getId(), sender.getUsername(), saved.getSenderRole(), saved.getMessage(), saved.getCreatedAt()
        );
    }

    private void authorizeMessageParticipant(AuthenticatedUser principal, StudentVerification sv) {
        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        if ("ADMIN".equals(principal.role())) {
            return;
        }
        if ("TEAM_LEAD".equals(principal.role())) {
            eventAccessGuard.assertEventAccess(principal, sv.getEvent().getId());
            return;
        }
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized to access verification messages");
    }

    private void requireAdmin(AuthenticatedUser admin) {
        if (admin == null || !"ADMIN".equals(admin.role())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Administrator access required");
        }
    }

    private ApprovalMessage saveMessageInternal(StudentVerification sv, User sender, String role, String text) {
        ApprovalMessage msg = new ApprovalMessage();
        msg.setVerification(sv);
        msg.setSender(sender);
        msg.setSenderRole(role);
        msg.setMessage(text);
        return messageRepository.save(msg);
    }

    private StudentVerification findOrThrow(Long id) {
        return verificationRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Verification record not found"));
    }

    private String generateUniqueStudentUsername(String regNo) {
        String base = "BF-" + regNo.trim().toUpperCase().replaceAll("[^A-Z0-9]", "");
        String candidate = base;
        int suffix = 1;
        while (userRepository.existsByUsernameIgnoreCase(candidate)) {
            candidate = base + "-" + suffix++;
        }
        return candidate;
    }

    private String generateTempPassword() {
        StringBuilder sb = new StringBuilder(12);
        for (int i = 0; i < 12; i++) {
            sb.append(TEMP_CHARS.charAt(RANDOM.nextInt(TEMP_CHARS.length())));
        }
        return sb.toString();
    }

    private VerificationDto.VerificationItem toDto(StudentVerification sv) {
        Student st = sv.getStudent();
        Registration reg = sv.getRegistration();
        User u = st.getUser();
        return new VerificationDto.VerificationItem(
                sv.getId(),
                reg.getId(),
                reg.getRegistrationCode(),
                sv.getEvent().getId(),
                sv.getEvent().getTitle(),
                st.getId(),
                st.getRegisterNo(),
                st.getName(),
                st.getCollege(),
                st.getDepartment(),
                st.getYear(),
                st.getEmail(),
                st.getPhone(),
                reg.getPaymentStatus().name(),
                reg.getSource().name(),
                sv.getTeamLeadStatus(),
                sv.getTeamLeadNotes(),
                sv.getAdminStatus(),
                sv.getAdminNotes(),
                u != null,
                u != null ? u.getUsername() : null,
                sv.getVerifiedAt(),
                sv.getApprovedAt()
        );
    }
}
