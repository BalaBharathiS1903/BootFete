package com.bhc.bootfeet.service;

import com.bhc.bootfeet.dto.RegistrationDto;
import com.bhc.bootfeet.dto.EventDto;
import com.bhc.bootfeet.entity.*;
import com.bhc.bootfeet.repository.*;
import com.bhc.bootfeet.security.AuthenticatedUser;
import com.bhc.bootfeet.security.EventAccessGuard;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class RegistrationService {

    private final RegistrationValidationService validationService;
    private final RegistrationRepository registrationRepository;
    private final StudentRepository studentRepository;
    private final TeamRepository teamRepository;
    private final StudentEventRepository studentEventRepository;
    private final MessageRepository messageRepository;
    private final RegistrationConflictRepository conflictRepository;
    private final RegistrationViewMapper mapper;
    private final EventAccessGuard eventAccessGuard;

    public RegistrationService(
            RegistrationValidationService validationService,
            RegistrationRepository registrationRepository,
            StudentRepository studentRepository,
            TeamRepository teamRepository,
            StudentEventRepository studentEventRepository,
            MessageRepository messageRepository,
            RegistrationConflictRepository conflictRepository,
            RegistrationViewMapper mapper,
            EventAccessGuard eventAccessGuard) {
        this.validationService = validationService;
        this.registrationRepository = registrationRepository;
        this.studentRepository = studentRepository;
        this.teamRepository = teamRepository;
        this.studentEventRepository = studentEventRepository;
        this.messageRepository = messageRepository;
        this.conflictRepository = conflictRepository;
        this.mapper = mapper;
        this.eventAccessGuard = eventAccessGuard;
    }

    public RegistrationDto.RegisterBatchResponse register(
            RegistrationDto.RegisterRequest req,
            RegistrationSource source,
            AuthenticatedUser actor) {
        return validationService.validateAndRegister(req, source, actor);
    }

    public List<RegistrationDto.RegisterBatchResponse> registerDepartment(RegistrationDto.DepartmentRequest request) {
        return validationService.registerDepartment(request);
    }

    public RegistrationDto.RegisterBatchResponse registerFromEventLead(
            AuthenticatedUser principal,
            RegistrationDto.RegisterRequest req) {
        Event assigned = eventAccessGuard.requireEventLeadAssignedEvent(principal);
        if (req.eventIds().size() != 1 || !req.eventIds().get(0).equals(assigned.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Event Head can only add manual entries for their assigned event");
        }
        return validationService.validateAndRegister(req, RegistrationSource.MANUAL, principal);
    }

    @Transactional(readOnly = true)
    public List<RegistrationDto.PublicRegistration> lookupByEmailAndRegisterNo(String email, String registerNo) {
        if ((email == null || email.isBlank()) && (registerNo == null || registerNo.isBlank())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Email and roll/register number are required");
        }
        if (email == null || email.isBlank() || registerNo == null || registerNo.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Provide both your registered email and roll/register number");
        }
        Student student = studentRepository.findByRegisterNoIgnoreCase(registerNo.trim())
                .filter(s -> s.getEmail().equalsIgnoreCase(email.trim()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No student found matching those details"));

        return studentEventRepository.findByStudentIdOrderByCreatedAtDesc(student.getId()).stream()
                .map(link -> {
                    Registration registration = link.getRegistration();
                    Event event = registration.getEvent();
                    Team team = registration.getTeam();
                    User user = student.getUser();
                    return new RegistrationDto.PublicRegistration(registration.getId(), registration.getRegistrationCode(),
                            event.getId(), event.getTitle(), event.getPrice(), student.getName(), student.getRegisterNo(),
                            team == null ? null : team.getTeamCode(), team == null ? null : team.getTeamName(), null,
                            event.getRounds().stream().map(EventDto.RoundView::fromEntity).toList(),
                            registration.getStatus(), registration.isNotifyStudent() ? registration.getRejectionReason() : null,
                            link.isQualified(), link.isCheckedIn(),
                            user == null || user.getUsername().startsWith("pending-") ? null : user.getUsername());
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public RegistrationDto.TeamPageView getTeamPage(String accessToken) {
        Team team = teamRepository.findByAccessToken(accessToken.trim()).filter(teamRecord -> !teamRecord.isArchived())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Team page not found"));

        List<Registration> regs = registrationRepository.findByTeamIdOrderByCreatedAtDesc(team.getId());
        List<RegistrationDto.PublicRegistration> regViews = mapper.views(regs).stream()
                .map(RegistrationDto.PublicRegistration::from).toList();
        List<Long> regIds = regs.stream().map(Registration::getId).toList();

        List<RegistrationDto.TeamMemberView> members = team.getMembers().stream()
                .map(tm -> {
                    Student st = tm.getStudent();
                    return new RegistrationDto.TeamMemberView(
                            st.getId(),
                            st.getRegisterNo(),
                            st.getName(),
                            st.getDepartment(),
                            st.getCollege(),
                            st.getYear(),
                            st.getEmail(),
                            null,
                            tm.isLeader(),
                            false,
                            false,
                            st.getUser() != null && !st.getUser().getUsername().startsWith("pending-") ? st.getUser().getUsername() : null
                    );
                })
                .toList();

        List<com.bhc.bootfeet.dto.MessageDto.MessageView> messages = regIds.isEmpty()
                ? List.of()
                : regIds.stream()
                    .flatMap(rid -> messageRepository.findByRegistrationIdOrderByCreatedAtAsc(rid).stream())
                    .filter(message -> message.getRecipientScope() == RecipientScope.STUDENT
                            || message.getRecipientScope() == RecipientScope.EVENT_STUDENTS
                            || (message.getRecipientScope() == RecipientScope.ALL && message.getRecipient() == null))
                    .map(MessagingService::toMessageView)
                    .toList();

        return new RegistrationDto.TeamPageView(
                team.getId(),
                team.getTeamCode(),
                team.getAccessToken(),
                team.getTeamName(),
                team.getLeader().getName(),
                team.getLeader().getRegisterNo(),
                members,
                regViews,
                messages
        );
    }

    @Transactional(readOnly = true)
    public List<RegistrationDto.RegistrationView> searchForAdmin(
            Long eventId,
            RegistrationStatus status,
            RegistrationSource source,
            String query, org.springframework.data.domain.Pageable page) {
        String q = (query != null && !query.isBlank()) ? "%" + query.trim().toLowerCase() + "%" : null;
        return mapper.views(registrationRepository.searchRegistrations(eventId, status, source, q, page));
    }

    @Transactional(readOnly = true)
    public List<Registration> searchEntitiesForExport(
            Long eventId,
            RegistrationStatus status,
            RegistrationSource source,
            String query) {
        String q = (query != null && !query.isBlank()) ? "%" + query.trim().toLowerCase() + "%" : null;
        var rows = registrationRepository.searchRegistrations(eventId, status, source, q, org.springframework.data.domain.Pageable.unpaged());
        // Fetch collections separately so the paged query never needs a collection join.
        var teamIds = rows.stream().map(Registration::getTeam).filter(java.util.Objects::nonNull)
                .map(Team::getId).distinct().toList();
        if (!teamIds.isEmpty()) teamRepository.findByIdIn(teamIds);
        return rows;
    }

    @Transactional(readOnly = true)
    public List<RegistrationDto.RegistrationView> listForEventRole(AuthenticatedUser principal, RegistrationStatus statusFilter) {
        Event assigned = eventAccessGuard.requireEventLeadAssignedEvent(principal);
        return mapper.views(registrationRepository.findByEventIdOrderByCreatedAtDesc(assigned.getId()).stream()
                .filter(r -> statusFilter == null || r.getStatus() == statusFilter)
                .toList());
    }

    @Transactional(readOnly = true)
    public List<RegistrationDto.ConflictView> listConflicts(AuthenticatedUser principal, Long eventId) {
        List<RegistrationConflict> list;
        if ("ADMIN".equals(principal.role())) {
            list = (eventId != null)
                    ? conflictRepository.findByEventIdOrderByCreatedAtDesc(eventId)
                    : conflictRepository.findAllByOrderByCreatedAtDesc();
        } else {
            Event assigned = eventAccessGuard.requireEventLeadAssignedEvent(principal);
            list = conflictRepository.findByEventIdOrderByCreatedAtDesc(assigned.getId());
        }
        return list.stream().map(mapper::toConflictView).toList();
    }
}
