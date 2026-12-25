package com.bhc.bootfeet.service;

import com.bhc.bootfeet.config.CacheConfig;
import org.springframework.cache.annotation.CacheEvict;
import com.bhc.bootfeet.dto.RegistrationDto;
import com.bhc.bootfeet.entity.*;
import com.bhc.bootfeet.repository.*;
import com.bhc.bootfeet.security.AuthenticatedUser;
import com.bhc.bootfeet.security.EventAccessGuard;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.*;

@Service
public class ApprovalService {


    private final RegistrationValidationService validation;
    private final TeamRepository teams;
    private final EventRepository eventRepository;
    private final RegistrationRepository registrationRepository;
    private final StudentEventRepository studentEventRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final StudentRepository studentRepository;
    private final MessageRepository messageRepository;
    private final NotificationRepository notificationRepository;
    private final EmailService emailService;
    private final AuditService auditService;
    private final EventAccessGuard eventAccessGuard;
    private final RegistrationViewMapper mapper;

    public ApprovalService(
            RegistrationValidationService validation,
            TeamRepository teams,
            EventRepository eventRepository,
            RegistrationRepository registrationRepository,
            StudentEventRepository studentEventRepository,
            UserRepository userRepository,
            RoleRepository roleRepository,
            StudentRepository studentRepository,
            MessageRepository messageRepository,
            NotificationRepository notificationRepository,
            EmailService emailService,
            AuditService auditService,
            EventAccessGuard eventAccessGuard,
            RegistrationViewMapper mapper) {
        this.validation = validation;
        this.teams = teams;
        this.eventRepository = eventRepository;
        this.registrationRepository = registrationRepository;
        this.studentEventRepository = studentEventRepository;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.studentRepository = studentRepository;
        this.messageRepository = messageRepository;
        this.notificationRepository = notificationRepository;
        this.emailService = emailService;
        this.auditService = auditService;
        this.eventAccessGuard = eventAccessGuard;
        this.mapper = mapper;
    }

    @CacheEvict(value = CacheConfig.CACHE_PUBLIC_EVENTS, allEntries = true)
    @Transactional
    public RegistrationDto.RegistrationView cancelByEventLead(
            AuthenticatedUser principal,
            Long registrationId,
            String reason) {
        Registration reg = findRegistrationOrThrow(registrationId);
        eventAccessGuard.assertEventLeadAccess(principal, reg.getEvent().getId());

        if (reg.getStatus() != RegistrationStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Registration is already " + reg.getStatus());
        }

        reg.setStatus(RegistrationStatus.CANCELLED);
        reg.setCancelledAt(LocalDateTime.now());
        reg.setRejectionReason(reason != null && !reason.isBlank() ? reason.trim() : "Cancelled by Event Head");
        reg = registrationRepository.save(reg);
        syncStudentEventStatuses(reg.getId(), RegistrationStatus.CANCELLED);

        auditService.log(principal.userId(), "EVENT_HEAD", "REGISTRATION_CANCELLED",
                "REGISTRATION", String.valueOf(registrationId),
                "Cancelled " + reg.getRegistrationCode() + ": " + reg.getRejectionReason());
        return mapper.toView(reg);
    }

    private Registration editable(AuthenticatedUser actor,Long id) {
        var reg = findRegistrationOrThrow(id);
        if ("STUDENT".equals(actor.role())) {
            if (reg.getStatus()!=RegistrationStatus.PENDING || reg.getStudent().getUser()==null
                    || !reg.getStudent().getUser().getId().equals(actor.userId()))
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Only your own pending entry can be changed");
        } else eventAccessGuard.assertCanAccessEvent(actor,reg.getEvent().getId());
        if (!reg.getStatus().consumesSlot() || reg.getWinnerPlace()!=null
                || reg.getFinalsScore()!=null || reg.getPrelimsScore()!=null)
            throw new ResponseStatusException(HttpStatus.CONFLICT,"This entry is closed or scored");
        return reg;
    }

    @Transactional
    public void editEntry(AuthenticatedUser actor, Long id, String notes, String teamName) {
        var reg = editable(actor,id);
        if (teamName != null && reg.getTeam()!=null && !teamName.trim().equals(reg.getTeam().getTeamName())) {
            if (teamName.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Enter a team name");
            if (!"ADMIN".equals(actor.role()) && registrationRepository.findByTeamIdOrderByCreatedAtDesc(reg.getTeam().getId())
                    .stream().anyMatch(other -> !other.getId().equals(id)))
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Only admin can rename a team shared across events");
            reg.getTeam().setTeamName(teamName.trim());
            auditService.log(actor.userId(),actor.role(),"TEAM_EDITED","TEAM",reg.getTeam().getId().toString(),teamName);
        }
        reg.setNotes(notes == null ? null : notes.trim());
        auditService.log(actor.userId(),actor.role(),"REGISTRATION_EDITED","REGISTRATION",id.toString(),reg.getRegistrationCode());
    }

    @CacheEvict(value=CacheConfig.CACHE_PUBLIC_EVENTS,allEntries=true)
    @Transactional
    public void deleteEntry(AuthenticatedUser actor, Long id) {
        var reg = editable(actor,id);
        reg.setStatus(RegistrationStatus.CANCELLED);
        reg.setCancelledAt(LocalDateTime.now());
        syncStudentEventStatuses(id,reg.getStatus());
        auditService.log(actor.userId(),actor.role(),"REGISTRATION_DELETED","REGISTRATION",id.toString(),reg.getRegistrationCode());
    }

    @CacheEvict(value = CacheConfig.CACHE_PUBLIC_EVENTS, allEntries = true)
    @Transactional
    public void archiveTeam(AuthenticatedUser actor,Long id) {
        if (!"ADMIN".equals(actor.role()))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Only admin can archive an entire team");
        var team = teams.findByIdForUpdate(id).filter(row -> !row.isArchived())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,"Team not found"));
        for (var entry : registrationRepository.findByTeamIdOrderByCreatedAtDesc(id)) {
            if (entry.getStatus().consumesSlot()) deleteEntry(actor,entry.getId());
        }
        team.archive();
        auditService.log(actor.userId(),actor.role(),"TEAM_DELETED","TEAM",id.toString(),team.getTeamCode());
    }

    @Transactional
    public RegistrationDto.RegistrationView markFinalist(
            AuthenticatedUser principal,
            Long registrationId,
            boolean qualified) {
        Registration reg = findRegistrationOrThrow(registrationId);
        if ("EVENT_HEAD".equals(principal.role())) {
            eventAccessGuard.assertEventLeadAccess(principal, reg.getEvent().getId());
        } else if (!"ADMIN".equals(principal.role())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only Event Head or Admin can mark finalists");
        }

        if (reg.getStatus() != RegistrationStatus.CONFIRMED) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only CONFIRMED participants can be marked as finalists");
        }

        User actor = userRepository.findById(principal.userId()).orElseThrow();
        List<StudentEvent> links = studentEventRepository.findByRegistrationId(reg.getId());
        for (StudentEvent se : links) {
            se.setQualified(qualified);
            se.setQualifiedAt(qualified ? LocalDateTime.now() : null);
            se.setQualifiedBy(qualified ? actor : null);
            studentEventRepository.save(se);
        }

        auditService.log(principal.userId(), principal.role(),
                qualified ? "FINALIST_QUALIFIED" : "FINALIST_UNMARKED",
                "REGISTRATION", String.valueOf(registrationId),
                reg.getRegistrationCode() + " qualified=" + qualified);
        return mapper.toView(reg);
    }

    @Transactional
    public RegistrationDto.RegistrationView markAttendance(
            AuthenticatedUser principal,
            Long registrationId,
            boolean checkedIn) {
        Registration reg = findRegistrationOrThrow(registrationId);
        if ("EVENT_HEAD".equals(principal.role())) {
            eventAccessGuard.assertEventLeadAccess(principal, reg.getEvent().getId());
        } else if (!"ADMIN".equals(principal.role())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only Event Head or Admin can mark check-in attendance");
        }

        if (reg.getStatus() != RegistrationStatus.CONFIRMED) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only CONFIRMED participants can be checked in");
        }

        User actor = userRepository.findById(principal.userId()).orElseThrow();
        List<StudentEvent> links = studentEventRepository.findByRegistrationId(reg.getId());
        if (links.isEmpty() || links.stream().anyMatch(link -> link.getStatus() != RegistrationStatus.CONFIRMED)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Refresh the roster before checking in this registration");
        }
        if (links.stream().allMatch(link -> link.isCheckedIn() == checkedIn)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Attendance already recorded. Refresh the roster.");
        }
        LocalDateTime now = LocalDateTime.now();
        for (StudentEvent se : links) {
            if (se.isCheckedIn() == checkedIn) continue;
            se.setCheckedIn(checkedIn);
            se.setCheckedInAt(checkedIn ? now : null);
            se.setCheckedInBy(checkedIn ? actor : null);
            studentEventRepository.save(se);
        }

        auditService.log(principal.userId(), principal.role(),
                checkedIn ? "ATTENDANCE_CHECKED_IN" : "ATTENDANCE_UNMARKED",
                "REGISTRATION", String.valueOf(registrationId),
                reg.getRegistrationCode() + " checkedIn=" + checkedIn);
        return mapper.toView(reg);
    }

    @CacheEvict(value = CacheConfig.CACHE_PUBLIC_EVENTS, allEntries = true)
    @Transactional
    public Map<String,Object> confirm(AuthenticatedUser actor, Long id) {
        Registration reg = findRegistrationOrThrow(id);
        eventAccessGuard.assertCanAccessEvent(actor,reg.getEvent().getId());
        if (reg.getStatus()!=RegistrationStatus.PENDING)
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Only pending registrations can be approved");
        return confirmAndProvision(reg,actor,reg.getNotes(),false,null);
    }

    @CacheEvict(value = CacheConfig.CACHE_PUBLIC_EVENTS, allEntries = true)
    @Transactional
    public RegistrationDto.RegistrationView rejectByHead(
            AuthenticatedUser principal,
            Long registrationId,
            String reason,
            boolean notifyStudent) {
        if (reason == null || reason.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Rejection reason is required");
        }
        Registration reg = findRegistrationOrThrow(registrationId);
        eventAccessGuard.assertEventLeadAccess(principal, reg.getEvent().getId());

        if (reg.getStatus() != RegistrationStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only pending registrations can be rejected");
        }

        return performRejection(reg, principal, reason.trim(), notifyStudent, false, null);
    }

    @CacheEvict(value = CacheConfig.CACHE_PUBLIC_EVENTS, allEntries = true)
    @Transactional
    public Map<String, Object> adminOverrideStatus(
            AuthenticatedUser admin,
            Long registrationId,
            RegistrationStatus targetStatus,
            String reason) {
        if (admin == null || !"ADMIN".equals(admin.role())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Admin access required");
        }
        if (reason == null || reason.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Override reason is required for audit logging");
        }

        Registration reg = findRegistrationOrThrow(registrationId);
        if (reg.getWinnerPlace() != null || reg.getPrelimsScore() != null || reg.getFinalsScore() != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Clear the competition entry before changing its status");
        }
        RegistrationStatus previous = reg.getStatus();
        if (targetStatus == null || previous == targetStatus) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Choose a different status");
        }
        if (!previous.consumesSlot() && targetStatus.consumesSlot()) {
            validation.checkReinstatement(reg);
            reg.setCancelledAt(null);
            reg.setRejectionReason(null);
            reg.setNotifyStudent(true);
        }

        if (targetStatus == RegistrationStatus.CONFIRMED) {
            return confirmAndProvision(reg, admin, null, true, reason.trim());
        } else if (targetStatus == RegistrationStatus.REJECTED) {
            RegistrationDto.RegistrationView view = performRejection(reg, admin, reason.trim(), true, true, reason.trim());
            return Map.of("registration", view);
        } else if (targetStatus == RegistrationStatus.CANCELLED) {
            reg.setStatus(RegistrationStatus.CANCELLED);
            reg.setCancelledAt(LocalDateTime.now());
            reg.setRejectionReason(reason.trim());
            reg.setOverrideBy(userRepository.findById(admin.userId()).orElse(null));
            reg.setOverrideReason(reason.trim());
            reg = registrationRepository.save(reg);
            syncStudentEventStatuses(reg.getId(), RegistrationStatus.CANCELLED);
            auditService.logOverride(admin.userId(), "ADMIN", "APPROVAL_OVERRIDE_CANCEL",
                    "REGISTRATION", String.valueOf(registrationId),
                    previous + " -> CANCELLED for " + reg.getRegistrationCode(), reason.trim());
            return Map.of("registration", mapper.toView(reg));
        } else {
            reg.setStatus(targetStatus);
            reg.setOverrideBy(userRepository.findById(admin.userId()).orElse(null));
            reg.setOverrideReason(reason.trim());
            reg = registrationRepository.save(reg);
            syncStudentEventStatuses(reg.getId(), targetStatus);
            auditService.logOverride(admin.userId(), "ADMIN", "APPROVAL_OVERRIDE_STATUS",
                    "REGISTRATION", String.valueOf(registrationId),
                    previous + " -> " + targetStatus + " for " + reg.getRegistrationCode(), reason.trim());
            return Map.of("registration", mapper.toView(reg));
        }
    }

    private Map<String, Object> confirmAndProvision(
            Registration reg,
            AuthenticatedUser actor,
            String notes,
            boolean isOverride,
            String overrideReason) {
        User actorUser = userRepository.findById(actor.userId()).orElseThrow();
        reg.setStatus(RegistrationStatus.CONFIRMED);
        reg.setConfirmedAt(LocalDateTime.now().truncatedTo(java.time.temporal.ChronoUnit.MICROS));
        reg.setEmailSent(false);
        if (notes != null && !notes.isBlank()) {
            reg.setNotes(notes.trim());
        }
        if (isOverride) {
            reg.setOverrideBy(actorUser);
            reg.setOverrideReason(overrideReason);
        }
        reg = registrationRepository.save(reg);
        syncStudentEventStatuses(reg.getId(), RegistrationStatus.CONFIRMED);

        Role studentRole = roleRepository.findByName(RoleName.STUDENT)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "STUDENT role missing"));

        List<StudentEvent> links = studentEventRepository.findByRegistrationId(reg.getId());
        if (links.isEmpty()) throw new ResponseStatusException(HttpStatus.CONFLICT, "Registration has no participants");
        List<EmailService.CredentialRecipient> emailRecipients = new ArrayList<>();
        List<String> portalUsernames = new ArrayList<>();

        for (StudentEvent se : links) {
            Student st = studentRepository.findAllByIdInOrderByIdAscForUpdate(List.of(se.getStudent().getId())).get(0);
            User portalUser = st.getUser();

            if (portalUser == null) {
                Optional<User> byEmail = userRepository.findByEmailIgnoreCase(st.getEmail());
                if (byEmail.isPresent()) {
                    User existing = byEmail.get();
                    if (existing.getRole().getName() != RoleName.STUDENT) {
                        throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already belongs to an event head or admin: " + st.getEmail());
                    }
                    portalUser = existing;
                    st.setUser(portalUser);
                    studentRepository.save(st);
                } else {
                    String username = UserIds.allocate(userRepository,st.getName(),st.getRegisterNo());
                    portalUser = new User();
                    portalUser.setUsername(username);
                    portalUser.setEmail(st.getEmail().trim().toLowerCase());
                    portalUser.setFullName(st.getName());
                    portalUser.setDepartment(st.getDepartment());
                    portalUser.setPhone(st.getPhone());
                    portalUser.setRole(studentRole);
                    portalUser.setActive(true);
                    portalUser = userRepository.save(portalUser);

                    st.setUser(portalUser);
                    studentRepository.save(st);
                }
            }

            if (portalUser.getUsername().startsWith("pending-")) {
                portalUser.setUsername(UserIds.allocate(userRepository,st.getName(),st.getRegisterNo()));
                portalUser.clearCode();
                portalUser.setTokenVersion(portalUser.getTokenVersion()+1);
            }
            portalUsernames.add(portalUser.getUsername());
            createNotification(
                    portalUser,
                    "Registration Confirmed: " + reg.getEvent().getTitle(),
                    "Your registration " + reg.getRegistrationCode() + " is confirmed! You can now access event tests."
            );

            emailRecipients.add(new EmailService.CredentialRecipient(
                    st.getEmail(),
                    st.getName(),
                    st.getRegisterNo(),
                    portalUser.getUsername()
            ));
        }

        if (notes != null && !notes.isBlank()) {
            Message msg = new Message();
            msg.setEvent(reg.getEvent());
            msg.setRegistration(reg);
            msg.setSender(actorUser);
            msg.setSenderRole(actor.role());
            msg.setRecipient(reg.getStudent().getUser());
            msg.setRecipientScope(RecipientScope.STUDENT);
            msg.setSubject("Registration Confirmed - " + reg.getEvent().getTitle());
            msg.setBody(notes.trim());
            messageRepository.save(msg);
        }

        Event ev = reg.getEvent();

        EmailService.ConfirmationMailRequest mailReq = new EmailService.ConfirmationMailRequest(
                reg.getId(),
                reg.getConfirmedAt(),
                reg.getRegistrationCode(),
                ev.getTitle(),
                ev.getEventType().name(),
                reg.getTeam() != null ? reg.getTeam().getTeamName() : null,
                reg.getTeam() != null ? reg.getTeam().getTeamCode() : null,
                reg.getTeam() != null ? reg.getTeam().getAccessToken() : null,
                ev.getPrice(),
                EmailService.toRoundLines(ev),
                emailRecipients
        );
        emailService.runAfterCommit(() -> emailService.sendConfirmationEmails(mailReq));

        if (isOverride) {
            auditService.logOverride(actor.userId(), "ADMIN", "APPROVAL_OVERRIDE_CONFIRM",
                    "REGISTRATION", String.valueOf(reg.getId()),
                    "Confirmed " + reg.getRegistrationCode() + " for " + ev.getTitle(), overrideReason);
        } else {
            auditService.log(actor.userId(), actor.role(), "REGISTRATION_CONFIRMED",
                    "REGISTRATION", String.valueOf(reg.getId()),
                    "Confirmed " + reg.getRegistrationCode() + " for " + ev.getTitle());
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("registration", mapper.toView(reg));
        result.put("portalUsernames", portalUsernames);
        result.put("emailQueued", emailService.isMailConfigured());
        return result;
    }

    private RegistrationDto.RegistrationView performRejection(
            Registration reg,
            AuthenticatedUser actor,
            String reason,
            boolean notifyStudent,
            boolean isOverride,
            String overrideReason) {
        User actorUser = userRepository.findById(actor.userId()).orElseThrow();
        reg.setStatus(RegistrationStatus.REJECTED);
        reg.setRejectionReason(reason);
        reg.setNotifyStudent(notifyStudent);
        if (isOverride) {
            reg.setOverrideBy(actorUser);
            reg.setOverrideReason(overrideReason);
        }
        reg = registrationRepository.save(reg);
        syncStudentEventStatuses(reg.getId(), RegistrationStatus.REJECTED);

        Message msg = new Message();
        msg.setEvent(reg.getEvent());
        msg.setRegistration(reg);
        msg.setSender(actorUser);
        msg.setSenderRole(actor.role());
        msg.setRecipient(notifyStudent ? reg.getStudent().getUser() : reg.getEvent().getEventHead());
        msg.setRecipientScope(notifyStudent ? RecipientScope.STUDENT : RecipientScope.EVENT_HEAD);
        msg.setSubject("Registration Rejected - " + reg.getRegistrationCode());
        msg.setBody(reason);
        msg.setEmailRequested(notifyStudent);
        messageRepository.save(msg);

        if (reg.getEvent().getEventHead() != null) {
            createNotification(
                    reg.getEvent().getEventHead(),
                    "Registration Rejected: " + reg.getEvent().getTitle(),
                    "Registration " + reg.getRegistrationCode() + " (" + reg.getStudent().getName() + ") was rejected: " + reason
            );
        }

        if (notifyStudent) {
            List<StudentEvent> links = studentEventRepository.findByRegistrationId(reg.getId());
            String eventTitle = reg.getEvent().getTitle();
            String code = reg.getRegistrationCode();
            var sends = new ArrayList<java.util.function.Supplier<java.util.concurrent.CompletableFuture<Boolean>>>();
            for (StudentEvent se : links) {
                Student student = se.getStudent();
                createNotification(student.getUser(), "Registration rejected: " + eventTitle, reason);
                String address = student.getEmail();
                String name = student.getName();
                sends.add(() -> emailService.sendRejectionEmail(address, name, eventTitle, code, reason));
            }
            emailService.trackDelivery(msg.getId(), sends);
        }

        if (isOverride) {
            auditService.logOverride(actor.userId(), "ADMIN", "APPROVAL_OVERRIDE_REJECT",
                    "REGISTRATION", String.valueOf(reg.getId()),
                    "Rejected " + reg.getRegistrationCode(), overrideReason);
        } else {
            auditService.log(actor.userId(), actor.role(), "REGISTRATION_REJECTED",
                    "REGISTRATION", String.valueOf(reg.getId()),
                    "Rejected " + reg.getRegistrationCode() + " (notifyStudent=" + notifyStudent + "): " + reason);
        }

        return mapper.toView(reg);
    }

    private void syncStudentEventStatuses(Long registrationId, RegistrationStatus newStatus) {
        List<StudentEvent> links = studentEventRepository.findByRegistrationId(registrationId);
        for (StudentEvent se : links) {
            se.setStatus(newStatus);
            if (newStatus != RegistrationStatus.CONFIRMED) {
                se.setCheckedIn(false);
                se.setCheckedInAt(null);
                se.setCheckedInBy(null);
                se.setQualified(false);
                se.setQualifiedAt(null);
                se.setQualifiedBy(null);
            }
            studentEventRepository.save(se);
        }
    }

    // Always lock event before registration, matching score entry and event completion.
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.MANDATORY)
    public Registration findRegistrationOrThrow(Long id) {
        Event event = eventRepository.lockForRegistration(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Registration not found"));
        CompetitionService.requireUnfinished(event);
        Registration reg = registrationRepository.findLockedById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Registration not found"));
        return reg;
    }

    private void createNotification(User user, String title, String text) {
        if (user == null) return;
        Notification n = new Notification();
        n.setUser(user);
        n.setTitle(title);
        n.setMessage(text);
        notificationRepository.save(n);
    }

}
