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

    // One transaction for the entire roster. Each event uses its own participating leader.
    @CacheEvict(value = CacheConfig.CACHE_PUBLIC_EVENTS, allEntries = true)
    @Transactional(isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public List<RegistrationDto.RegisterBatchResponse> registerDepartment(RegistrationDto.DepartmentRequest request) {
        var violations = validator.validate(request);
        if (!violations.isEmpty())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, violations.iterator().next().getMessage());
        var first = request.members().get(0).student();
        if ("Other".equalsIgnoreCase(first.department().trim()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter the department name");
        if (first.college() == null || first.college().isBlank())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "College is required");
        var rolls = new TreeSet<String>(String.CASE_INSENSITIVE_ORDER);
        var emails = new TreeSet<String>(String.CASE_INSENSITIVE_ORDER);
        var groups = new TreeMap<Long, List<RegistrationDto.DepartmentEntry>>();
        for (var entry : request.members()) {
            var s = entry.student();
            if (entry.eventDetails() != null && !entry.eventIds().containsAll(entry.eventDetails().keySet()))
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Details must belong to selected events");
            if (s.college() == null || !first.college().trim().equalsIgnoreCase(s.college().trim())
                    || !first.department().trim().equalsIgnoreCase(s.department().trim()))
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Use one college and department");
            if (!rolls.add(s.registerNo().trim()) || !emails.add(s.email().trim()))
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Duplicate department member: " + s.name());
            if (new HashSet<>(entry.eventIds()).size() != entry.eventIds().size())
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Duplicate event for " + s.name());
            for (Long id : entry.eventIds()) groups.computeIfAbsent(id, key -> new ArrayList<>()).add(entry);
        }
        var events = groups.keySet().stream().map(id -> eventRepository.findLockedById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown event"))).toList();
        var ids = request.members().stream().map(RegistrationDto.DepartmentEntry::student)
                .sorted(Comparator.comparing(s -> s.registerNo().trim(), String.CASE_INSENSITIVE_ORDER))
                .map(studentResolutionHelper::resolveSafely).sorted().toList();
        var students = studentRepository.findAllByIdInOrderByIdAscForUpdate(ids);
        if (students.size() != ids.size() || students.stream().anyMatch(s ->
                !first.college().trim().equalsIgnoreCase(s.getCollege())
                || !first.department().trim().equalsIgnoreCase(s.getDepartment())))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Check the college and department of existing students");

        var results = new ArrayList<RegistrationDto.RegisterBatchResponse>();
        for (Event event : events) {
            var roster = groups.get(event.getId());
            if (event.getEventType() == EventType.TEAM) {
                results.add(registerRoster(event, roster, request.shift()));
            } else {
                for (var entry : roster) results.add(registerRoster(event, List.of(entry), request.shift()));
            }
        }
        return results;
    }

    private RegistrationDto.RegisterBatchResponse registerRoster(Event event, List<RegistrationDto.DepartmentEntry> roster, String shift) {
        var lead = roster.get(0);
        var s = lead.student();
        var others = roster.stream().skip(1).map(RegistrationDto.DepartmentEntry::student).toList();
        String teamName = event.getEventType() == EventType.TEAM ? s.department().trim() + " - " + s.registerNo().trim() : null;
        var req = new RegistrationDto.RegisterRequest(s.name(), s.registerNo(), s.college(), s.department(),
                s.year(), s.email(), s.phone(), List.of(event.getId()), teamName, null, others, false, null, lead.formAnswers());
        try {
            Map<String, String> details = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
            for (var member : roster) {
                String value = member.eventDetails() == null ? null : member.eventDetails().get(event.getId());
                if (value != null && !value.isBlank()) details.put(member.student().registerNo().trim(), value.strip());
            }
            return validateAndRegister(req, RegistrationSource.WEBSITE, null, shift, details);
        } catch (ResponseStatusException ex) {
            throw new ResponseStatusException(ex.getStatusCode(), event.getTitle() + " / " + s.name() + " — " + ex.getReason());
        }
    }

    @CacheEvict(value = CacheConfig.CACHE_PUBLIC_EVENTS, allEntries = true)
    @Transactional(isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public RegistrationDto.RegisterBatchResponse validateAndRegister(
            RegistrationDto.RegisterRequest req,
            RegistrationSource source,
            AuthenticatedUser actor) {
        return validateAndRegister(req, source, actor, null, Map.of());
    }

    private RegistrationDto.RegisterBatchResponse validateAndRegister(
            RegistrationDto.RegisterRequest req, RegistrationSource source, AuthenticatedUser actor,
            String shift, Map<String, String> details) {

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
        if (uniqueEventIds.size() != req.eventIds().size()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Already registered for this event");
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

        if (hasTeamEvent && existingTeam == null && (req.teamName() == null || req.teamName().isBlank())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Team name is required");
        }
        for (Event ev : orderedEvents) {
            if (!hasTeamEvent && participantInputs.size() > 1) {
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

        // Resolve each student in the registration transaction, then lock in ID order.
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

        // A mixed request enters only the primary student in the individual event.
        Map<Event, List<Student>> rosters = new LinkedHashMap<>();
        for (Event event : orderedEvents) {
            rosters.put(event, event.getEventType() == EventType.TEAM ? orderedParticipants : List.of(leaderStudent));
        }
        validateRegistration(existingTeam, rosters);

        // Create a new team only after all rosters pass validation.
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

        // Persist exactly the rosters that were validated.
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
            reg.setDepartmentShift(shift);
            reg.setTeam(ev.getEventType() == EventType.TEAM ? teamToUse : null);
            reg.setStatus(RegistrationStatus.PENDING);
            reg.setSource(override ? RegistrationSource.ADMIN_OVERRIDE : source);
            if (override) {
                reg.setOverrideBy(overrideActor);
                reg.setOverrideReason(req.overrideReason().trim());
            }
            Registration savedReg = registrationRepository.save(reg);

            for (Student st : rosters.get(ev)) {
                StudentEvent se = studentEventRepository.findByStudentIdAndEventId(st.getId(), ev.getId())
                        .orElseGet(StudentEvent::new);
                if (se.getId() != null && se.getStatus().consumesSlot()) {
                    throw duplicateRegistration(st, ev);
                }
                se.setCheckedIn(false);
                se.setCheckedInAt(null);
                se.setCheckedInBy(null);
                se.setStudent(st);
                se.setEventDetails(details.get(st.getRegisterNo()));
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
        // A saved team code identifies the roster. It does not grant another private link.
        String issuedToken = source == RegistrationSource.WEBSITE && existingTeam == null && teamToUse != null
                ? teamToUse.getAccessToken() : null;
        return new RegistrationDto.RegisterBatchResponse(
                createdViews,
                teamToUse != null ? teamToUse.getTeamCode() : null,
                issuedToken,
                issuedToken == null ? null : "/team/" + issuedToken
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
        validateRegistration(team, Map.of(event, roster));
        checkDepartment(event,reg.getStudent());
    }

    private void checkDepartment(Event event,Student leader) {
        if ("Marketing".equalsIgnoreCase(event.getBaseTitle()) && registrationRepository.departmentEntered(
                event.getId(),leader.getDepartment(),leader.getCollege()))
            throw new ResponseStatusException(HttpStatus.CONFLICT,event.getTitle() + " allows one team per college department");
    }

    private void validateRegistration(Team team, Map<Event, List<Student>> rosters) {
        var ids = rosters.values().stream().flatMap(List::stream).map(Student::getId).distinct().toList();
        Map<Long, List<Event>> schedule = new HashMap<>();
        for (StudentEvent link : studentEventRepository.findByStudentIdInAndStatusIn(ids, ACTIVE_STATUSES)) {
            schedule.computeIfAbsent(link.getStudent().getId(), id -> new ArrayList<>()).add(link.getEvent());
        }

        // Report a duplicate before a capacity error, even when the team is full.
        for (var entry : rosters.entrySet()) {
            Event event = entry.getKey();
            for (Student student : entry.getValue()) {
                if (schedule.getOrDefault(student.getId(), List.of()).stream()
                        .anyMatch(existing -> existing.getId().equals(event.getId()))) {
                    throw duplicateRegistration(student, event);
                }
            }
        }

        if (team != null) {
            long added = rosters.keySet().stream().filter(e -> e.getEventType() == EventType.TEAM).count();
            long active = registrationRepository.countByTeamIdAndStatusIn(team.getId(), ACTIVE_STATUSES);
            if (active + added > MAX_EVENTS_PER_TEAM) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Maximum 2 events allowed for team " + team.getTeamName());
            }
        }

        for (var entry : rosters.entrySet()) {
            Event event = entry.getKey();
            for (Student student : entry.getValue()) {
                List<Event> attending = schedule.computeIfAbsent(student.getId(), id -> new ArrayList<>());
                String prefix = event.getEventType() == EventType.TEAM ? student.getName() + " — " : "";
                if (attending.size() >= MAX_EVENTS_PER_STUDENT) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, prefix + "Maximum 2 events allowed");
                }
                for (Event existing : attending) {
                    for (Round round : existing.getRounds()) {
                        if (event.getRounds().stream().anyMatch(round::overlapsTime)) {
                            String range = round.getStartTime().format(TIME_FMT) + "-" + round.getEndTime().format(TIME_FMT);
                            throw new ResponseStatusException(HttpStatus.CONFLICT,
                                    prefix + "Time clash with " + existing.getTitle() + " (" + range + ")");
                        }
                    }
                }
                attending.add(event);
            }
        }
    }

    private ResponseStatusException duplicateRegistration(Student student, Event event) {
        return new ResponseStatusException(HttpStatus.CONFLICT, event.getEventType() == EventType.TEAM
                ? student.getName() + " is already in a team for this event"
                : "Already registered for this event");
    }

    private List<RegistrationDto.MemberInput> buildParticipantInputs(RegistrationDto.RegisterRequest req, Team existingTeam) {
        if (existingTeam != null && (req.members() == null || req.members().isEmpty())) {
            return existingTeam.getMembers().stream()
                    .sorted(java.util.Comparator.comparing(TeamMember::isLeader).reversed())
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
