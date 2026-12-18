package com.bhc.bootfeet.service;

import com.bhc.bootfeet.config.CacheConfig;
import org.springframework.cache.annotation.CacheEvict;
import com.bhc.bootfeet.dto.RegistrationDto;
import com.bhc.bootfeet.entity.*;
import com.bhc.bootfeet.repository.*;
import com.bhc.bootfeet.security.AuthenticatedUser;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
public class RegistrationValidationService {

    public static final int MAX_EVENTS_PER_STUDENT = 2;
    public static final int MAX_EVENTS_PER_TEAM = 2;
    private static final List<RegistrationStatus> ACTIVE_STATUSES = List.of(
            RegistrationStatus.PENDING,

            RegistrationStatus.CONFIRMED
    );
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private final EventRepository eventRepository;
    private final StudentRepository studentRepository;
    private final TeamRepository teamRepository;
    private final RegistrationRepository registrationRepository;
    private final StudentEventRepository studentEventRepository;
    private final UserRepository userRepository;
    private final StudentResolutionHelper studentResolutionHelper;
    private final RegistrationViewMapper mapper;
    private final AuditService auditService;
    private final EmailService mail;

    private final RegistrationFormService forms;
    private final jakarta.validation.Validator validator;

    public RegistrationValidationService(
            RegistrationFormService forms,
            jakarta.validation.Validator validator,
            EventRepository eventRepository,
            StudentRepository studentRepository,
            TeamRepository teamRepository,
            RegistrationRepository registrationRepository,
            StudentEventRepository studentEventRepository,
            UserRepository userRepository,
            StudentResolutionHelper studentResolutionHelper,
            RegistrationViewMapper mapper,
            AuditService auditService, EmailService mail) {
        this.mail = mail;
        this.forms = forms;
        this.validator = validator;
        this.eventRepository = eventRepository;
        this.studentRepository = studentRepository;
        this.teamRepository = teamRepository;
        this.registrationRepository = registrationRepository;
        this.studentEventRepository = studentEventRepository;
        this.userRepository = userRepository;
        this.studentResolutionHelper = studentResolutionHelper;
        this.mapper = mapper;
        this.auditService = auditService;
    }

    @CacheEvict(value = CacheConfig.CACHE_PUBLIC_EVENTS, allEntries = true)
    @Transactional(isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public RegistrationDto.RegisterBatchResponse validateAndRegister(
            RegistrationDto.RegisterRequest req,
            RegistrationSource source,
            AuthenticatedUser actor) {

        var violations = validator.validate(req);
        if (!violations.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, violations.iterator().next().getMessage());
        }
        boolean override = Boolean.TRUE.equals(req.overrideRules());
        User overrideActor = null;
        if (override) {
            if (actor == null || !"ADMIN".equals(actor.role())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only Admin can override registration rules");
            }
            if (req.overrideReason() == null || req.overrideReason().isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Override reason is required");
            }
            overrideActor = userRepository.findById(actor.userId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Admin user not found"));
        }

        List<Long> uniqueEventIds = req.eventIds().stream()
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (uniqueEventIds.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select at least one event");
        }
        if (uniqueEventIds.size() > MAX_EVENTS_PER_STUDENT) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Maximum 2 events allowed");
        }

        // Order event locks consistently with completion and form changes.
        List<Event> events = uniqueEventIds.stream().sorted()
                .map(eventRepository::findLockedById).flatMap(Optional::stream).toList();
        if (events.size() != uniqueEventIds.size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "One or more selected events do not exist");
        }
        Map<Long, Event> eventMap = new LinkedHashMap<>();
        events.forEach(e -> eventMap.put(e.getId(), e));
        List<Event> orderedEvents = uniqueEventIds.stream().map(eventMap::get).toList();

        for (Event event : orderedEvents) {
            CompetitionService.requireUnfinished(event);
            if ((!event.isPublished() || !event.isOpen()) && !override) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Registration is closed for: " + event.getTitle());
            }
        }

        boolean hasTeamEvent = orderedEvents.stream().anyMatch(e -> e.getEventType() == EventType.TEAM);
        boolean hasIndividualEvent = orderedEvents.stream().anyMatch(e -> e.getEventType() == EventType.INDIVIDUAL);
        if (hasTeamEvent && hasIndividualEvent && orderedEvents.size() > 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please register Individual and Team events separately");
        }

        // Resolve existing team if teamCode is provided
        Team existingTeam = null;
        if (req.teamCode() != null && !req.teamCode().isBlank()) {
            if (!hasTeamEvent) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Team codes require a team event");
            Team foundTeam = teamRepository.findByTeamCodeIgnoreCase(req.teamCode().trim())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Team not found: " + req.teamCode()));
            existingTeam = teamRepository.findByIdForUpdate(foundTeam.getId()).orElseThrow();
            if (existingTeam.isArchived()) throw new ResponseStatusException(HttpStatus.CONFLICT, "This team has been archived");
            Student leader = existingTeam.getLeader();
            if (!leader.getRegisterNo().equalsIgnoreCase(req.registerNo().trim())
                    || !leader.getEmail().equalsIgnoreCase(req.email().trim())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Team leader details do not match");
            }
            if (req.members() != null && !req.members().isEmpty()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Existing teams use the saved roster");
            }
        }

        // Build deduplicated participant list (leader + members)
        List<RegistrationDto.MemberInput> participantInputs = buildParticipantInputs(req, existingTeam);
        boolean isMultiMemberRequest = participantInputs.size() > 1 || hasTeamEvent;

        if (hasTeamEvent && existingTeam == null && (req.teamName() == null || req.teamName().isBlank())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Team name is required");
        }
        for (Event ev : orderedEvents) {
            if (ev.getEventType() == EventType.INDIVIDUAL && participantInputs.size() > 1) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        ev.getTitle() + " is an INDIVIDUAL event (only 1 participant allowed)"
                );
            }
            if (ev.getEventType() == EventType.TEAM) {
                if (participantInputs.size() < ev.getMinTeamSize() || participantInputs.size() > ev.getMaxTeamSize()) {
                    throw new ResponseStatusException(
                            HttpStatus.BAD_REQUEST,
                            ev.getTitle() + " requires between " + ev.getMinTeamSize() + " and " + ev.getMaxTeamSize() + " team members"
                    );
                }
            }
        }

        // Step 1: Resolve each student in the registration transaction, then acquire sorted PESSIMISTIC_WRITE locks
        List<Long> resolvedStudentIds = new ArrayList<>();
        for (RegistrationDto.MemberInput mi : participantInputs) {
            resolvedStudentIds.add(studentResolutionHelper.resolveSafely(mi));
        }

        List<Long> sortedIds = resolvedStudentIds.stream().distinct().sorted().toList();
        if (sortedIds.size() != resolvedStudentIds.size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Duplicate student detected within team members");
        }

        List<Student> lockedStudents = studentRepository.findAllByIdInOrderByIdAscForUpdate(sortedIds);
        Map<Long, Student> studentById = new LinkedHashMap<>();
        lockedStudents.forEach(s -> studentById.put(s.getId(), s));

        // Only the admin directory may change a shared profile after registration.
        if (lockedStudents.stream().anyMatch(Student::isArchived))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Contact the admin about this student record");

        Student leaderStudent = studentById.get(resolvedStudentIds.get(0));
        List<Student> orderedParticipants = resolvedStudentIds.stream().map(studentById::get).toList();

        checkSlots(existingTeam,orderedParticipants,orderedEvents,isMultiMemberRequest);

        // Step 4: Create Team (if TEAM event and no existingTeam)
        Team teamToUse = existingTeam;
        if (hasTeamEvent && teamToUse == null) {
            teamToUse = new Team();
            teamToUse.setTeamCode(generateUniqueTeamCode());
            teamToUse.setAccessToken(UUID.randomUUID().toString().replace("-", ""));
            teamToUse.setTeamName(req.teamName().trim());
            teamToUse.setLeader(leaderStudent);
            for (int i = 0; i < orderedParticipants.size(); i++) {
                TeamMember tm = new TeamMember();
                tm.setTeam(teamToUse);
                tm.setStudent(orderedParticipants.get(i));
                tm.setLeader(i == 0);
                teamToUse.getMembers().add(tm);
            }
            teamToUse = teamRepository.save(teamToUse);
        }

        // Step 5: Persist Registration + StudentEvent rows atomically in ONE transaction
        List<RegistrationDto.RegistrationView> createdViews = new ArrayList<>();
        for (Event ev : orderedEvents) {
            Registration reg = new Registration();
            checkDepartment(ev,leaderStudent);
            reg.setRegistrationCode(generateUniqueRegistrationCode());
            reg.setEvent(ev);
            if (source == RegistrationSource.WEBSITE) {
                reg.setFormAnswers(forms.validateAnswers(ev, req.formAnswers()));
            }
            reg.setStudent(leaderStudent);
            reg.setTeam(ev.getEventType() == EventType.TEAM ? teamToUse : null);
            reg.setStatus(RegistrationStatus.PENDING);
            reg.setSource(override ? RegistrationSource.ADMIN_OVERRIDE : source);
            if (override) {
                reg.setOverrideBy(overrideActor);
                reg.setOverrideReason(req.overrideReason().trim());
            }
            Registration savedReg = registrationRepository.save(reg);

            for (Student st : orderedParticipants) {
                StudentEvent se = studentEventRepository.findByStudentIdAndEventId(st.getId(), ev.getId())
                        .orElseGet(StudentEvent::new);
                if (se.getId() != null && se.getStatus().consumesSlot()) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "Already registered for this event");
                }
                se.setCheckedIn(false);
                se.setCheckedInAt(null);
                se.setCheckedInBy(null);
                se.setStudent(st);
                se.setEvent(ev);
                se.setRegistration(savedReg);
                se.setTeam(ev.getEventType() == EventType.TEAM ? teamToUse : null);
                se.setStatus(RegistrationStatus.PENDING);
                se.setQualified(false);
                se.setQualifiedAt(null);
                se.setQualifiedBy(null);
                studentEventRepository.save(se);
            }

            if (override) {
                auditService.logOverride(
                        overrideActor.getId(),
                        "ADMIN",
                        "REGISTRATION_RULE_OVERRIDE",
                        "REGISTRATION",
                        String.valueOf(savedReg.getId()),
                        "Enrolled " + leaderStudent.getRegisterNo() + " in " + ev.getTitle() + " bypassing validation rules",
                        req.overrideReason().trim()
                );
            }

            Registration reloaded = registrationRepository.findWithDetailsById(savedReg.getId()).orElse(savedReg);
            createdViews.add(mapper.toView(reloaded));
        }

        String summary = createdViews.stream().map(row -> row.eventTitle()+" · "+row.registrationCode())
                .collect(java.util.stream.Collectors.joining("\n"));
        mail.runAfterCommit(() -> mail.alertAdmin("New registrations",
                "Pending entries from "+source+"\n"+summary,createdViews.get(0).id().toString()));
        return new RegistrationDto.RegisterBatchResponse(
                createdViews,
                teamToUse != null ? teamToUse.getTeamCode() : null,
                teamToUse != null ? teamToUse.getAccessToken() : null,
                teamToUse != null ? "/team/" + teamToUse.getAccessToken() : null
        );
    }

    // The caller holds the event and registration locks. A released place may have
    // been taken since rejection, so repeat the same roster and slot checks.
    void checkReinstatement(Registration reg) {
        Event event=reg.getEvent();
        Team team=reg.getTeam()==null ? null : teamRepository.findByIdForUpdate(reg.getTeam().getId()).orElseThrow();
        if (team!=null && team.isArchived())
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Archived team");
        var ids=studentEventRepository.findByRegistrationId(reg.getId()).stream()
                .map(link->link.getStudent().getId()).sorted().toList();
        int expected=team==null ? 1 : team.getMembers().size();
        if (ids.size()!=expected || !ids.contains(reg.getStudent().getId()) ||
                (event.getEventType()==EventType.TEAM)!=(team!=null) ||
                expected<event.getMinTeamSize() || expected>event.getMaxTeamSize())
            throw new ResponseStatusException(HttpStatus.CONFLICT,"The original roster is no longer eligible");
        var roster=studentRepository.findAllByIdInOrderByIdAscForUpdate(ids);
        if (roster.stream().anyMatch(Student::isArchived))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Archived student");
        checkSlots(team,roster,List.of(event),team!=null);
        checkDepartment(event,reg.getStudent());
    }

    private void checkDepartment(Event event,Student leader) {
        if ("Marketing".equalsIgnoreCase(event.getTitle()) && registrationRepository.departmentEntered(
                event.getId(),leader.getDepartment(),leader.getCollege()))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Marketing allows one team per college department");
    }

    private void checkSlots(Team existingTeam,List<Student> orderedParticipants,List<Event> orderedEvents,
                            boolean isMultiMemberRequest) {
        // Step 2: Validate Team Rules (if team already exists)
        if (existingTeam != null) {
            long teamActiveCount = registrationRepository.countByTeamIdAndStatusIn(existingTeam.getId(), ACTIVE_STATUSES);
            if (teamActiveCount + orderedEvents.size() > MAX_EVENTS_PER_TEAM) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Maximum 2 events allowed for team " + existingTeam.getTeamName()
                );
            }
        }

        // Step 3: Validate EVERY participant against existing active registrations AND pairwise among requested events
        var activeByStudent = studentEventRepository.findByStudentIdInAndStatusIn(
                orderedParticipants.stream().map(Student::getId).toList(), ACTIVE_STATUSES).stream()
                .collect(java.util.stream.Collectors.groupingBy(se -> se.getStudent().getId()));

        List<Event> acceptedInBatch = new ArrayList<>();
        for (Event newEvent : orderedEvents) {
            for (Student st : orderedParticipants) {
                List<StudentEvent> existingActive = activeByStudent.getOrDefault(st.getId(),List.of());

                // Duplicate registration check
                boolean alreadyRegistered = existingActive.stream()
                        .anyMatch(se -> se.getEvent().getId().equals(newEvent.getId()))
                        || acceptedInBatch.stream().anyMatch(e -> e.getId().equals(newEvent.getId()));
                if (alreadyRegistered) {
                    String msg = isMultiMemberRequest
                            ? "Already registered for this event (" + st.getName() + ")"
                            : "Already registered for this event";
                    throw new ResponseStatusException(HttpStatus.CONFLICT, msg);
                }

                // Max 2 events check
                if (existingActive.size() + acceptedInBatch.size() + 1 > MAX_EVENTS_PER_STUDENT) {
                    String msg = isMultiMemberRequest
                            ? "Maximum 2 events allowed (" + st.getName() + ")"
                            : "Maximum 2 events allowed";
                    throw new ResponseStatusException(HttpStatus.CONFLICT, msg);
                }

                // Round overlap check against ALL existing active events
                for (StudentEvent existingSe : existingActive) {
                    assertNoRoundOverlap(st, newEvent, existingSe.getEvent());
                }

                // Round overlap check against previously accepted events in this same request
                for (Event batchEv : acceptedInBatch) {
                    assertNoRoundOverlap(st, newEvent, batchEv);
                }
            }
            acceptedInBatch.add(newEvent);
        }
    }

    private void assertNoRoundOverlap(Student student, Event newEvent, Event existingEvent) {
        List<Round> newRounds = newEvent.getRounds() != null ? newEvent.getRounds() : List.of();
        List<Round> existingRounds = existingEvent.getRounds() != null ? existingEvent.getRounds() : List.of();

        for (Round nr : newRounds) {
            for (Round er : existingRounds) {
                if (nr.overlapsTime(er)) {
                    String range = er.getStartTime().format(TIME_FMT) + "-" + er.getEndTime().format(TIME_FMT);
                    throw new ResponseStatusException(
                            HttpStatus.CONFLICT,
                            student.getName() + " clashes with " + existingEvent.getTitle() + " (" + range + ")"
                    );
                }
            }
        }
    }

    private List<RegistrationDto.MemberInput> buildParticipantInputs(RegistrationDto.RegisterRequest req, Team existingTeam) {
        if (existingTeam != null && (req.members() == null || req.members().isEmpty())) {
            return existingTeam.getMembers().stream()
                    .map(tm -> {
                        Student s = tm.getStudent();
                        return new RegistrationDto.MemberInput(
                                s.getName(), s.getRegisterNo(), s.getCollege(),
                                s.getDepartment(), s.getYear(), s.getEmail(), s.getPhone()
                        );
                    })
                    .toList();
        }

        RegistrationDto.MemberInput leader = new RegistrationDto.MemberInput(
                req.name(), req.registerNo(), req.college(), req.department(), req.year(), req.email(), req.phone()
        );

        List<RegistrationDto.MemberInput> list = new ArrayList<>();
        list.add(leader);

        if (req.members() != null) {
            String leaderReg = leader.registerNo().trim().toUpperCase();
            String leaderEmail = leader.email().trim().toLowerCase();
            Set<String> seenRegs = new HashSet<>();
            Set<String> seenEmails = new HashSet<>();
            seenRegs.add(leaderReg);
            seenEmails.add(leaderEmail);

            for (RegistrationDto.MemberInput m : req.members()) {
                String mReg = m.registerNo().trim().toUpperCase();
                String mEmail = m.email().trim().toLowerCase();
                if (mReg.equals(leaderReg) && mEmail.equals(leaderEmail)) {
                    continue; // leader listed inside members array too
                }
                if (!seenRegs.add(mReg) || !seenEmails.add(mEmail)) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Duplicate member in team: " + m.name());
                }
                list.add(m);
            }
        }
        return list;
    }

    private String generateUniqueRegistrationCode() {
        String code;
        do {
            code = "BF-2027-" + randomToken(6);
        } while (registrationRepository.existsByRegistrationCode(code));
        return code;
    }

    private String generateUniqueTeamCode() {
        String code;
        do {
            code = "TM-2027-" + randomToken(5);
        } while (teamRepository.findByTeamCodeIgnoreCase(code).isPresent());
        return code;
    }

    private String randomToken(int len) {
        StringBuilder sb = new StringBuilder(len);
        for (int i = 0; i < len; i++) {
            sb.append(CODE_CHARS.charAt(RANDOM.nextInt(CODE_CHARS.length())));
        }
        return sb.toString();
    }
}
