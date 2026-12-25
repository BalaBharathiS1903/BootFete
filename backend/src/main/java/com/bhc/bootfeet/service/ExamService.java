package com.bhc.bootfeet.service;

import com.bhc.bootfeet.dto.ExamDto;
import com.bhc.bootfeet.dto.QuestionBankDto;
import com.bhc.bootfeet.entity.*;
import com.bhc.bootfeet.repository.*;
import com.bhc.bootfeet.security.AuthenticatedUser;
import com.bhc.bootfeet.security.StudentAccessGuard;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class ExamService {

    private static final List<RegistrationStatus> ACTIVE_REG_STATUSES = List.of(
            RegistrationStatus.PENDING,

            RegistrationStatus.CONFIRMED
    );

    private final ExamTestRepository testRepository;
    private final TestQuestionRepository testQuestionRepository;
    private final QuestionBankRepository bankRepository;
    private final QuestionRepository questionRepository;
    private final AttemptRepository attemptRepository;
    private final AnswerRepository answerRepository;
    private final ResultRepository resultRepository;
    private final ViolationRepository violationRepository;
    private final EventRepository eventRepository;
    private final UserRepository userRepository;
    private final NotificationRepository notificationRepository;
    private final RegistrationRepository registrationRepository;
    private final StudentEventRepository studentEventRepository;
    private final StudentAccessGuard studentAccessGuard;
    private final AuditService auditService;

    private final AttemptDecisionRepository decisions;

    @org.springframework.beans.factory.annotation.Autowired private EmailService mail;

    public ExamService(
            AttemptDecisionRepository decisions,
            ExamTestRepository testRepository,
            TestQuestionRepository testQuestionRepository,
            QuestionBankRepository bankRepository,
            QuestionRepository questionRepository,
            AttemptRepository attemptRepository,
            AnswerRepository answerRepository,
            ResultRepository resultRepository,
            ViolationRepository violationRepository,
            EventRepository eventRepository,
            UserRepository userRepository,
            NotificationRepository notificationRepository,
            RegistrationRepository registrationRepository,
            StudentEventRepository studentEventRepository,
            StudentAccessGuard studentAccessGuard,
            AuditService auditService) {
        this.decisions = decisions;
        this.testRepository = testRepository;
        this.testQuestionRepository = testQuestionRepository;
        this.bankRepository = bankRepository;
        this.questionRepository = questionRepository;
        this.attemptRepository = attemptRepository;
        this.answerRepository = answerRepository;
        this.resultRepository = resultRepository;
        this.violationRepository = violationRepository;
        this.eventRepository = eventRepository;
        this.userRepository = userRepository;
        this.notificationRepository = notificationRepository;
        this.registrationRepository = registrationRepository;
        this.studentEventRepository = studentEventRepository;
        this.studentAccessGuard = studentAccessGuard;
        this.auditService = auditService;
    }

    @Transactional
    public ExamDto.TestSummary createTest(AuthenticatedUser admin, ExamDto.CreateTestRequest req) {
        Event event = eventRepository.findLockedById(req.eventId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found"));
        CompetitionService.requireUnfinished(event);
        if (req.questionBankId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Question bank ID is required");
        }
        QuestionBank qb = bankRepository.findLockedById(req.questionBankId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Question bank not found"));
        if (!"APPROVED".equals(qb.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only APPROVED question banks can be used in tests");
        }
        if (!qb.getEvent().getId().equals(event.getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Question bank does not belong to the selected event");
        }

        List<Question> questions = questionRepository.findByQuestionBankIdOrderByIdAsc(qb.getId());
        if (questions.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Question bank has no questions");
        }

        String mode = (req.testMode() != null && "PRACTICE".equalsIgnoreCase(req.testMode())) ? "PRACTICE" : "LIVE";
        int totalMarks = questions.stream().mapToInt(Question::getMarks).sum();
        int duration = req.durationMinutes() != null ? req.durationMinutes() : 30;
        int passing = req.passingMarks() != null ? req.passingMarks() : Math.max(1, totalMarks / 2);
        int maxViol = req.maxViolations() != null ? req.maxViolations() : 3;
        if (passing > totalMarks) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Passing marks cannot exceed " + totalMarks);
        }
        if ("LIVE".equals(mode) && (maxViol != 3 || Boolean.FALSE.equals(req.proctoringEnabled()))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Live exams require proctoring with exactly three strikes");
        }
        // Only practice can open on creation. A live exam always needs an explicit start.
        boolean active = "PRACTICE".equals(mode) && Boolean.TRUE.equals(req.active()) && req.scheduledStartAt() == null;

        String initialStatus = active ? "LIVE" : (req.scheduledStartAt() != null ? "SCHEDULED" : "READY");

        User creator = userRepository.findById(admin.userId()).orElseThrow();
        ExamTest test = new ExamTest();
        test.setEvent(event);
        test.setQuestionBank(qb);
        test.setCapacity(req.capacity());
        test.setTitle(req.title().trim());
        test.setDescription(req.description());
        test.setTestMode(mode);
        test.setStatus(initialStatus);
        test.setDurationMinutes(duration);
        test.setTotalMarks(totalMarks);
        test.setPassingMarks(passing);
        test.setMaxViolations(3);
        test.setActive(active);
        test.setProctoringEnabled(true);
        test.setExamDate(scheduleDate(req.examDate(), req.scheduledStartAt()));
        test.setScheduledStartAt(req.scheduledStartAt());
        if (active) {
            test.setActualStartAt(LocalDateTime.now());
        }
        test.setCreatedBy(creator);
        test = testRepository.save(test);

        int order = 1;
        for (Question q : questions) {
            TestQuestion tq = new TestQuestion();
            tq.setTest(test);
            tq.setQuestion(q);
            tq.setQuestionOrder(order++);
            testQuestionRepository.save(tq);
        }

        qb.setLocked(true);
        bankRepository.save(qb);

        auditService.log(admin.userId(), "ADMIN", "TEST_CREATED", "TEST", String.valueOf(test.getId()), test.getTitle() + " [" + initialStatus + "]");
        return toTestSummary(test);
    }

    private java.time.LocalDate scheduleDate(java.time.LocalDate examDate, LocalDateTime start) {
        if (examDate != null && (start == null || !examDate.equals(start.toLocalDate()))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Provide a start time on the selected exam date");
        }
        return start == null ? null : start.toLocalDate();
    }

    @Transactional
    public ExamDto.TestSummary scheduleTest(AuthenticatedUser admin, Long testId, ExamDto.ScheduleTestRequest req) {
        ExamTest test = findTestOrThrow(testId);
        requireStatus(test, "READY", "SCHEDULED", "DRAFT");
        test.setExamDate(scheduleDate(req.examDate(), req.scheduledStartAt()));
        test.setScheduledStartAt(req.scheduledStartAt());
        if (req.durationMinutes() != null) {
            test.setDurationMinutes(req.durationMinutes());
        }
        test.setStatus("SCHEDULED");
        test.setActive(false);
        test = testRepository.save(test);

        auditService.log(admin.userId(), "ADMIN", "EXAM_SCHEDULED", "TEST", String.valueOf(testId),
                "Scheduled for " + req.examDate() + " " + req.scheduledStartAt());
        return toTestSummary(test);
    }

    @Transactional
    public void edit(AuthenticatedUser actor,Long id,String title,String description,int minutes) {
        var test = findTestOrThrow(id);
        requireStatus(test,"DRAFT","READY","SCHEDULED");
        test.setTitle(title.trim());
        test.setDescription(description);
        test.setDurationMinutes(minutes);
        auditService.log(actor.userId(),actor.role(),"TEST_EDITED","TEST",id.toString(),title);
    }

    @Transactional
    public ExamDto.TestSummary startTest(AuthenticatedUser admin, Long testId) {
        ExamTest test = findTestOrThrow(testId);
        CompetitionService.requireUnfinished(test.getEvent());
        if (!"APPROVED".equals(test.getQuestionBank().getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Question bank must be APPROVED before starting");
        }
        requireStatus(test, "READY", "SCHEDULED", "DRAFT");
        if (test.getScheduledStartAt() != null && test.getScheduledStartAt().isAfter(LocalDateTime.now(java.time.ZoneId.of("Asia/Kolkata")))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Scheduled start time has not arrived");
        }
        if ("LIVE".equals(test.getTestMode())) {
            test.setProctoringEnabled(true);
            test.setMaxViolations(3);
        }

        test.setStatus("LIVE");
        test.setResultsPublished(false);
        test.setActive(true);
        if (test.getActualStartAt() == null) {
            test.setActualStartAt(LocalDateTime.now());
        }
        test.setPausedAt(null);
        test = testRepository.save(test);

        notifyConfirmedStudents(test, "Test Started: " + test.getTitle(),
                "The test '" + test.getTitle() + "' for " + test.getEvent().getTitle() + " is now LIVE.");

        auditService.log(admin.userId(), "ADMIN", "EXAM_STARTED", "TEST", String.valueOf(testId), test.getTitle());
        return toTestSummary(test);
    }

    @Transactional
    public ExamDto.TestSummary pauseTest(AuthenticatedUser admin, Long testId) {
        ExamTest test = findTestOrThrow(testId);
        if (!"LIVE".equals(test.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only a LIVE examination can be paused");
        }
        test.setStatus("PAUSED");
        test.setPausedAt(LocalDateTime.now());
        test = testRepository.save(test);

        auditService.log(admin.userId(), "ADMIN", "EXAM_PAUSED", "TEST", String.valueOf(testId), test.getTitle());
        return toTestSummary(test);
    }

    @Transactional
    public ExamDto.TestSummary resumeTest(AuthenticatedUser admin, Long testId) {
        ExamTest test = findTestOrThrow(testId);
        if (!"PAUSED".equals(test.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only a PAUSED examination can be resumed");
        }
        long pausedSeconds = 0L;
        if (test.getPausedAt() != null) {
            pausedSeconds = Math.max(0L, Duration.between(test.getPausedAt(), LocalDateTime.now()).getSeconds());
        }
        test.setTotalPausedSeconds(test.getTotalPausedSeconds() + pausedSeconds);
        test.setPausedAt(null);
        test.setStatus("LIVE");
        test.setActive(true);
        test = testRepository.save(test);

        if (pausedSeconds > 0) {
            List<Attempt> activeAttempts = attemptRepository.findByTestIdOrderByStartedAtDesc(testId).stream()
                    .filter(a -> "IN_PROGRESS".equals(a.getStatus()))
                    .toList();
            for (Attempt a : activeAttempts) {
                a.setExpiresAt(a.getExpiresAt().plusSeconds(pausedSeconds));
                attemptRepository.save(a);
            }
        }

        notifyConfirmedStudents(test, "Test Resumed: " + test.getTitle(),
                "The test '" + test.getTitle() + "' has been resumed by the Administrator.");

        auditService.log(admin.userId(), "ADMIN", "EXAM_RESUMED", "TEST", String.valueOf(testId),
                "Resumed after " + pausedSeconds + "s pause");
        return toTestSummary(test);
    }

    @Transactional
    public ExamDto.TestSummary endTest(AuthenticatedUser admin, Long testId) {
        ExamTest test = findTestOrThrow(testId);
        requireStatus(test, "LIVE", "PAUSED");
        expireSeats(admin, testId);
        test.setStatus("COMPLETED");
        test.setResultsPublished(false);
        test.setActive(false);
        test.setEndedAt(LocalDateTime.now());
        test.setEndedByUserId(admin.userId());
        test.setPausedAt(null);
        test = testRepository.save(test);

        List<Attempt> inProgress = attemptRepository.findByTestIdOrderByStartedAtDesc(testId).stream()
                .filter(a -> "IN_PROGRESS".equals(a.getStatus()))
                .toList();
        for (Attempt a : inProgress) {
            finalizeAttempt(a, "AUTO_SUBMITTED");
        }

        auditService.log(admin.userId(), "ADMIN", "EXAM_ENDED", "TEST", String.valueOf(testId),
                "Auto-submitted " + inProgress.size() + " active attempt(s)");
        return toTestSummary(test);
    }

    @Transactional
    public ExamDto.TestSummary cancelTest(AuthenticatedUser admin, Long testId) {
        ExamTest test = findTestOrThrow(testId);
        requireStatus(test, "DRAFT", "READY", "SCHEDULED", "LIVE", "PAUSED");
        test.setPausedAt(null);
        expireSeats(admin, testId);
        test.setStatus("CANCELLED");
        test.setActive(false);
        test.setEndedAt(LocalDateTime.now());
        test.setEndedByUserId(admin.userId());
        test = testRepository.save(test);

        auditService.log(admin.userId(), "ADMIN", "EXAM_CANCELLED", "TEST", String.valueOf(testId), test.getTitle());
        return toTestSummary(test);
    }

    @Transactional
    public ExamDto.TestSummary publishResults(AuthenticatedUser admin, Long testId) {
        ExamTest test = findTestOrThrow(testId);
        requireStatus(test, "COMPLETED");
        if (test.isResultsPublished()) return toTestSummary(test);
        if (resultRepository.existsByTestIdAndPassedIsNull(testId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Finish manual grading before publishing results");
        }
        test.setResultsPublished(true);
        test = testRepository.save(test);

        notifyConfirmedStudents(test, "Results Published: " + test.getTitle(),
                "Results for '" + test.getTitle() + "' are now published in your Student Portal.");

        auditService.log(admin.userId(), "ADMIN", "RESULTS_PUBLISHED", "TEST", String.valueOf(testId), test.getTitle());
        return toTestSummary(test);
    }

    @Transactional(readOnly = true)
    public List<ExamDto.TestSummary> listAllTests() {
        return summaries(testRepository.findAllByOrderByCreatedAtDesc());
    }

    @Transactional
    public ExamDto.TestSummary toggleTestActive(AuthenticatedUser admin, Long testId) {
        ExamTest test = findTestOrThrow(testId);
        if (test.isActive()) {
            return endTest(admin, testId);
        }
        return startTest(admin, testId);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getLiveMonitor(Long testId) {
        ExamTest test = findTestOrThrow(testId);
        List<Attempt> attempts = attemptRepository.findByTestIdOrderByStartedAtDesc(testId);
        var eligible = studentEventRepository.findByEventIdAndStatus(test.getEvent().getId(), RegistrationStatus.CONFIRMED)
                .stream().map(link -> link.getStudent().getId()).collect(java.util.stream.Collectors.toSet());
        long totalEligible = eligible.size();
        long distinctJoined = attempts.stream().map(a -> a.getStudent().getId()).filter(eligible::contains).distinct().count();
        long inProgress = attempts.stream().filter(a -> "IN_PROGRESS".equals(a.getStatus())).count();
        long submitted = attempts.stream().filter(a -> "SUBMITTED".equals(a.getStatus()) || "AUTO_SUBMITTED".equals(a.getStatus())).count();
        long disqualified = attempts.stream().filter(a -> "DISQUALIFIED".equals(a.getStatus())).count();
        long notStarted = Math.max(0, totalEligible - distinctJoined);

        long remainingExamSeconds = computeRemainingExamSeconds(test);

        var ids = attempts.stream().map(Attempt::getId).toList();
        var reviews = attempts.stream().filter(a -> a.getReviewStatus()!=null).map(Attempt::getId).toList();
        var results = resultRepository.findByTestIdOrderByScoreDescCreatedAtAsc(testId).stream()
                .collect(java.util.stream.Collectors.toMap(result -> result.getAttempt().getId(), result -> result));
        var logs = violationRepository.findByAttemptIdInOrderByCreatedAtAsc(ids).stream()
                .collect(java.util.stream.Collectors.groupingBy(v -> v.getAttempt().getId()));
        var history = decisions.findByAttemptIdInOrderByIdDesc(reviews).stream()
                .collect(java.util.stream.Collectors.groupingBy(d -> d.attempt.getId()));
        var responses = answerRepository.findByAttemptIdIn(reviews).stream()
                .collect(java.util.stream.Collectors.groupingBy(ans -> ans.getAttempt().getId()));
        List<Map<String, Object>> attemptRows = attempts.stream().map(a -> {
            Optional<Result> res = Optional.ofNullable(results.get(a.getId()));
            List<Violation> viols = logs.getOrDefault(a.getId(),List.of());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("attemptId", a.getId());
            m.put("reviewStatus", a.getReviewStatus());
            if (a.getReviewStatus() != null) {
                m.put("decisions", history.getOrDefault(a.getId(),List.of()).stream()
                        .map(d -> Map.of("action",d.decision, "reason",d.explanation, "at",d.decidedAt,
                                "actorId",d.actorId,"destination",d.destination == null ? "—" : d.destination.getTitle(),
                                "replacement",d.replacement == null ? "—" : d.replacement.getId().toString())).toList());
                m.put("answers",responses.getOrDefault(a.getId(),List.of()).stream()
                        .map(ans -> Map.of("question",ans.getQuestion().getQuestionText(),"answer",
                                Objects.toString(ans.getSelectedOption(),"") + Objects.toString(ans.getAnswerText(),""))).toList());
            }
            m.put("studentName", a.getStudent().getName());
            m.put("registerNo", a.getStudent().getRegisterNo());
            m.put("status", a.getStatus());
            m.put("violationCount", a.getViolationCount());
            m.put("maxViolations", test.getMaxViolations());
            m.put("startedAt", a.getStartedAt());
            m.put("expiresAt", a.getExpiresAt());
            m.put("submittedAt", a.getSubmittedAt());
            m.put("score", res.filter(r -> r.isPassed() != null).map(Result::getScore).orElse(null));
            m.put("recentViolations", viols.stream()
                    .map(v -> Map.of("type", v.getViolationType(), "details", v.getDetails() != null ? v.getDetails() : "", "at", v.getCreatedAt()))
                    .toList());
            return m;
        }).toList();

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("test", toTestSummary(test));
        resp.put("totalEligible", totalEligible);
        resp.put("joinedCount", distinctJoined);
        resp.put("inProgressCount", inProgress);
        resp.put("submittedCount", submitted);
        resp.put("disqualifiedCount", disqualified);
        resp.put("notStartedCount", notStarted);
        resp.put("remainingSeconds", remainingExamSeconds);
        resp.put("attempts", attemptRows);
        return resp;
    }

    @Transactional(readOnly = true)
    public List<ExamDto.ResultItem> getTestResults(Long testId) {
        return resultRepository.findByTestIdOrderByScoreDescCreatedAtAsc(testId).stream()
                .map(r -> toResultItem(r, false))
                .toList();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getStudentDashboard(AuthenticatedUser principal) {
        Student student = studentAccessGuard.requireStudent(principal);
        List<StudentEvent> allLinks = studentEventRepository.findByStudentIdOrderByCreatedAtDesc(student.getId());
        List<Long> confirmedEventIds = allLinks.stream()
                .filter(se -> se.getStatus() == RegistrationStatus.CONFIRMED)
                .map(se -> se.getEvent().getId())
                .distinct()
                .toList();

        List<ExamDto.TestSummary> availableTests = confirmedEventIds.isEmpty()
                ? List.of()
                : summaries(testRepository.findByEventIdInOrderByCreatedAtDesc(confirmedEventIds).stream()
                        .filter(t -> !"DRAFT".equals(t.getStatus()) && !"CANCELLED".equals(t.getStatus()))
                        .toList());

        List<ExamDto.ResultItem> results = resultRepository.findByStudentIdOrderByCreatedAtDesc(student.getId()).stream()
                .filter(r -> published(r.getTest()) || "PRACTICE".equalsIgnoreCase(r.getTest().getTestMode()))
                .map(r -> toResultItem(r, true))
                .toList();

        List<Map<String, Object>> notifications = notificationRepository.findByUserIdOrderByCreatedAtDesc(principal.userId()).stream()
                .limit(15)
                .map(n -> Map.<String, Object>of(
                        "id", n.getId(),
                        "title", n.getTitle(),
                        "message", n.getMessage(),
                        "isRead", n.isRead(),
                        "createdAt", n.getCreatedAt()
                ))
                .toList();

        List<Map<String, Object>> confirmedEvents = allLinks.stream()
                .filter(se -> se.getStatus() == RegistrationStatus.CONFIRMED)
                .map(se -> {
                    Map<String, Object> evMap = new LinkedHashMap<>();
                    evMap.put("eventId", se.getEvent().getId());
                    evMap.put("eventTitle", se.getEvent().getTitle());
            evMap.put("price",se.getEvent().getPrice());
                    evMap.put("qualified", se.isQualified());
                    evMap.put("rounds", EmailService.toRoundLines(se.getEvent()));
                    return evMap;
                })
                .toList();

        return Map.of(
                "studentName", student.getName(),
                "registerNo", student.getRegisterNo(),
                "department", student.getDepartment(),
                "approvedEventCount", confirmedEventIds.size(),
                "confirmedEvents", confirmedEvents,
                "activeSlots",allLinks.stream().filter(link -> link.getStatus().consumesSlot())
                    .map(link -> Map.of("id",link.getEvent().getId(),"title",link.getEvent().getTitle(),
                            "rounds",link.getEvent().getRounds().stream().map(com.bhc.bootfeet.dto.EventDto.RoundView::fromEntity).toList())).toList(),
                "pending",allLinks.stream().filter(se -> se.getStatus()==RegistrationStatus.PENDING
                        && se.getRegistration().getStudent().getId().equals(student.getId()))
                    .map(se -> Map.of("id",se.getRegistration().getId(),"eventTitle",se.getEvent().getTitle(),"price",se.getEvent().getPrice(),
                            "teamName",se.getTeam()==null?"":se.getTeam().getTeamName(),
                            "notes",Objects.toString(se.getRegistration().getNotes(),""))).toList(),
                "tests", availableTests,
                "results", results,
                "notifications", notifications
        );
    }

    @Transactional(readOnly=true)
    public List<Map<String,Object>> retests(int page) {
        return retestPage(null,page);
    }

    @Transactional(readOnly=true)
    public List<Map<String,Object>> retestPage(Long eventId,int page) {
        var request = org.springframework.data.domain.PageRequest.of(Math.max(0,page),25);
        var attempts = eventId==null ? attemptRepository.findByStatusOrderByIdDesc("DISQUALIFIED",request)
                : attemptRepository.findByTestEventIdAndStatusOrderByIdDesc(eventId,"DISQUALIFIED",request);
        var violations = violationRepository.findByAttemptIdInOrderByCreatedAtAsc(attempts.stream().map(Attempt::getId).toList())
                .stream().collect(java.util.stream.Collectors.groupingBy(v -> v.getAttempt().getId()));
        return attempts.stream().map(a -> Map.<String,Object>of(
                "id",a.getId(),"name",a.getStudent().getName(),"event",a.getTest().getEvent().getTitle(),
                "test",a.getTest().getTitle(),"mode",a.getTest().getTestMode(),"at",a.getSubmittedAt(),
                "status",Objects.toString(a.getReviewStatus(),"PENDING"),
                "requestedAt",Objects.toString(a.getRetestRequestedAt(),""),
                "reason",Objects.toString(a.getRetestReason(),""),
                "violations",violations.getOrDefault(a.getId(),List.of()).stream()
                    .map(v -> Map.of("type",v.getViolationType(),"at",v.getCreatedAt(),
                            "details",Objects.toString(v.getDetails(),""))).toList())).toList();
    }

    @Transactional(readOnly=true)
    public List<ExamDto.TestSummary> eventTests(Long eventId) {
        return summaries(testRepository.findByEventIdInOrderByCreatedAtDesc(List.of(eventId)));
    }

    @Transactional(readOnly=true)
    public List<ExamDto.ResultItem> eventResults(Long eventId,Long testId) {
        if (!findTestOrThrow(testId).getEvent().getId().equals(eventId))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,"This test belongs to another event");
        return getTestResults(testId);
    }

    @Transactional
    public void requestRetest(AuthenticatedUser actor,Long eventId,Long id,String reason) {
        Attempt a = attemptRepository.findLockedById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,"Attempt not found"));
        if (!"EVENT_HEAD".equals(actor.role()) || !a.getTest().getEvent().getId().equals(eventId))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,"This attempt belongs to another event");
        if (!"DISQUALIFIED".equals(a.getStatus()) || !"PENDING".equals(a.getReviewStatus())
                || a.getRetestRequestedAt()!=null)
            throw new ResponseStatusException(HttpStatus.CONFLICT,"A request is already open or this attempt is ineligible");
        a.requestRetest(actor.userId(),reason.trim());
        auditService.log(actor.userId(),actor.role(),"RETEST_REQUESTED","ATTEMPT",id.toString(),reason.trim());
        String summary = a.getTest().getEvent().getTitle()+" · "+a.getTest().getTitle()+"\n"
                +a.getStudent().getName()+" · attempt "+id+"\n"+reason.trim()+"\nReview under Admin → Retest Requests.";
        mail.runAfterCommit(() -> mail.alertAdmin("Retest requested",summary,id.toString()));
    }

    private static class ExpiredAttempt extends ResponseStatusException {
        ExpiredAttempt() {
            super(HttpStatus.CONFLICT, "Your previous test attempt expired and was auto-submitted");
        }
    }

    private void expireSeats(AuthenticatedUser admin, Long testId) {
        for (AttemptDecision d : decisions.findByDestinationIdAndReservationKeyIsNotNull(testId)) {
            d.reservationKey = null;
            if (d.replacement != null) d.replacement.setStatus("EXPIRED");
            d.attempt.setReviewStatus("SEAT_EXPIRED");
            auditService.log(admin.userId(),"ADMIN","RESERVATION_EXPIRED","ATTEMPT",d.attempt.getId().toString(),"Test closed");
        }
    }

    private String seatKey(Student student, ExamTest test) {
        return student.getId() + ":" + ("PRACTICE".equals(test.getTestMode()) ? "p"+test.getId() : test.getEvent().getId());
    }

    // Always called with the test row locked. A restored seat counts only once.
    private void checkCapacity(ExamTest test, Student student) {
        if (test.getCapacity() == null) return;
        Set<Long> seats = new HashSet<>();
        attemptRepository.findByTestIdOrderByStartedAtDesc(test.getId()).forEach(a -> seats.add(a.getStudent().getId()));
        decisions.findByDestinationIdAndReservationKeyIsNotNull(test.getId())
                .forEach(d -> seats.add(d.attempt.getStudent().getId()));
        if (!seats.contains(student.getId()) && seats.size() >= test.getCapacity())
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Test is at capacity");
    }

    @Transactional(isolation=org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public void decide(AuthenticatedUser admin, Long id, ExamDto.ReviewRequest request) {
        if (!"ADMIN".equals(admin.role())) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        Attempt a = attemptRepository.findLockedById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,"Attempt not found"));
        boolean confirm = request.decision() == ExamDto.Decision.CONFIRM;
        boolean restore = request.decision() == ExamDto.Decision.RESTORE;
        if (!"PENDING".equals(a.getReviewStatus()) && (confirm ||
                (!"CONFIRMED".equals(a.getReviewStatus()) && !"SEAT_EXPIRED".equals(a.getReviewStatus()))))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"This attempt is not awaiting this decision");
        Student student = a.getStudent();
        AttemptDecision entry = new AttemptDecision();
        entry.attempt = a;
        entry.actorId = admin.userId();
        entry.decision = request.decision().name();
        entry.explanation = request.explanation().trim();
        if (!confirm) {
            Long target = restore ? a.getTest().getId() : request.destinationId();
            if (target == null || (!restore && target.equals(a.getTest().getId())))
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Select another session");
            ExamTest t = testRepository.findByIdForUpdate(target)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,"Test not found"));
            requireStatus(t,"SCHEDULED","READY","LIVE","PAUSED");
            if (!t.getTestMode().equals(a.getTest().getTestMode()) || !"APPROVED".equals(t.getQuestionBank().getStatus())
                    || !t.getEvent().getId().equals(a.getTest().getEvent().getId())
                    || student.getUser() == null || !student.getUser().isActive()
                    || student.getUser().getRole().getName() != RoleName.STUDENT
                    || !studentEventRepository.existsByStudentIdAndEventIdAndStatus(student.getId(), t.getEvent().getId(), RegistrationStatus.CONFIRMED))
                throw new ResponseStatusException(HttpStatus.CONFLICT,"Student or test is ineligible");
            studentEventRepository.lockForExam(student.getId(),t.getEvent().getId())
                    .filter(link -> link.getStatus()==RegistrationStatus.CONFIRMED)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT,"Confirmation required"));
            String key = seatKey(student,t);
            if (decisions.findByReservationKey(key).isPresent()
                    || (!restore && attemptRepository.existsByStudentIdAndTestId(student.getId(),target)))
                throw new ResponseStatusException(HttpStatus.CONFLICT,"Student already assigned or attempted this test");
            if ("LIVE".equals(t.getTestMode()) && attemptRepository.hasActiveLiveAttempt(student.getId(),t.getEvent().getId()))
                throw new ResponseStatusException(HttpStatus.CONFLICT,"Student already has a live attempt for this event");
            checkCapacity(t, student);
            entry.destination = t;
            entry.reservationKey = key;
            Attempt reserved = new Attempt();
            reserved.setStudent(student);
            reserved.setTest(t);
            reserved.setStatus("RESERVED");
            reserved.setStartedAt(LocalDateTime.now());
            reserved.setExpiresAt(reserved.getStartedAt().plusMinutes(t.getDurationMinutes()));
            entry.replacement = attemptRepository.save(reserved);
        }
        a.setReviewStatus(confirm ? "CONFIRMED" : restore ? "RESTORED" : "REASSIGNED");
        decisions.save(entry);
        auditService.logOverride(admin.userId(),"ADMIN","TEST_"+a.getReviewStatus(),"ATTEMPT",id.toString(),
                "From test "+a.getTest().getId()+" to "+(entry.destination == null ? "none" : entry.destination.getId()),entry.explanation);
        if (student.getUser() != null) {
            Notification n = new Notification();
            n.setUser(student.getUser());
            n.setTitle("Test review · "+a.getReviewStatus());
            String email = student.getEmail(), event = a.getTest().getEvent().getTitle();
            String body = (confirm ? "Retest declined for " + a.getTest().getTitle()
                    : "Retest approved for " + entry.destination.getTitle()) + ".\n" + entry.explanation;
            mail.runAfterCommit(() -> mail.sendNotificationMessageEmail(email,"Retest decision",event,"Admin","ADMIN",body));
            n.setMessage(confirm ? "Disqualification confirmed for "+a.getTest().getTitle()
                    : "Your eligible session is "+entry.destination.getTitle()+" (#"+entry.destination.getId()+")");
            notificationRepository.save(n);
        }
    }

    @Transactional(noRollbackFor = ExpiredAttempt.class, isolation=org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public ExamDto.AttemptSession startOrResumeAttempt(AuthenticatedUser principal, Long testId) {
        Student student = studentAccessGuard.requireStudent(principal);
        ExamTest test = testRepository.findByIdForUpdate(testId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Test not found"));
        studentAccessGuard.assertEventConfirmed(student, test.getEvent().getId());

        if ("PAUSED".equals(test.getStatus())) {
            throw new ResponseStatusException(HttpStatus.LOCKED, "Examination is currently paused by the administrator. Please wait.");
        }
        if ("COMPLETED".equals(test.getStatus()) || "CANCELLED".equals(test.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This examination has already ended.");
        }
        if (!"LIVE".equals(test.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Your examination has not started yet. Please wait for the administrator to start the test."
            );
        }

        List<Attempt> existingAttempts = attemptRepository.findByStudentIdAndTestIdForUpdate(student.getId(), testId);
        Optional<Attempt> inProgress = existingAttempts.stream()
                .filter(a -> "IN_PROGRESS".equals(a.getStatus()))
                .findFirst();

        Attempt attempt;
        if (inProgress.isPresent()) {
            attempt = inProgress.get();
            if (!LocalDateTime.now().isBefore(attempt.getExpiresAt())) {
                finalizeAttempt(attempt, "AUTO_SUBMITTED");
                throw new ExpiredAttempt();
            }
        } else {
            boolean live = "LIVE".equalsIgnoreCase(test.getTestMode());
            if (live) studentEventRepository.lockForExam(student.getId(),test.getEvent().getId())
                    .filter(link -> link.getStatus()==RegistrationStatus.CONFIRMED)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT,"Confirmation required"));
            if (live && attemptRepository.hasActiveLiveAttempt(student.getId(),test.getEvent().getId()))
                throw new ResponseStatusException(HttpStatus.CONFLICT,"Finish the active attempt before starting another session");
            if (live && attemptRepository.hasUnresolvedReview(student.getId(),test.getEvent().getId()))
                throw new ResponseStatusException(HttpStatus.CONFLICT,"Administrator clearance is required before another live session");
            AttemptDecision seat = decisions.findByReservationKey(seatKey(student,test)).orElse(null);
            if (!live && seat == null && existingAttempts.stream().anyMatch(a -> "DISQUALIFIED".equals(a.getStatus())
                    && !"RESTORED".equals(a.getReviewStatus())))
                throw new ResponseStatusException(HttpStatus.CONFLICT,"You were disqualified. Contact the admin for a retest.");
            if (seat != null && !seat.destination.getId().equals(testId))
                throw new ResponseStatusException(HttpStatus.CONFLICT,"Use the assigned session: "+seat.destination.getTitle());
            checkCapacity(test,student);
            if (live && seat == null && !existingAttempts.isEmpty()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "LIVE test allows only one attempt");
            }
            LocalDateTime now = LocalDateTime.now();
            attempt = seat != null && seat.replacement != null ? seat.replacement : new Attempt();
            attempt.setTest(test);
            attempt.setStudent(student);
            attempt.setStatus("IN_PROGRESS");
            attempt.setStartedAt(now);
            attempt.setExpiresAt(now.plusMinutes(test.getDurationMinutes()));
            attempt.setViolationCount(0);
            attempt = attemptRepository.save(attempt);
            if (seat != null) {
                seat.replacement = attempt;
                seat.reservationKey = null;
            }
        }

        return buildAttemptSession(attempt);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getAttemptStatus(AuthenticatedUser principal, Long attemptId) {
        Student student = studentAccessGuard.requireStudent(principal);
        Attempt attempt = findAttemptOwnedOrThrow(attemptId, student.getId());
        ExamTest test = attempt.getTest();
        long remaining = computeAttemptRemainingSeconds(attempt, test);

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("attemptStatus", attempt.getStatus());
        resp.put("testStatus", test.getStatus());
        resp.put("remainingSeconds", remaining);
        resp.put("violationCount", attempt.getViolationCount());
        resp.put("maxViolations", test.getMaxViolations());
        if (!"IN_PROGRESS".equals(attempt.getStatus())) {
            resultRepository.findByAttemptId(attemptId).ifPresent(r -> resp.put("result", toResultItem(r, true)));
        }
        return resp;
    }

    @Transactional
    public Map<String, Object> saveAnswer(AuthenticatedUser principal, Long attemptId, ExamDto.SaveAnswerRequest req) {
        Student student = studentAccessGuard.requireStudent(principal);
        Attempt attempt = findAttemptOwnedOrThrow(attemptId, student.getId());
        ExamTest test = attempt.getTest();

        if ("PAUSED".equals(test.getStatus())) {
            throw new ResponseStatusException(HttpStatus.LOCKED, "Examination is paused by the administrator");
        }
        if ("COMPLETED".equals(test.getStatus()) || "CANCELLED".equals(test.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Examination has ended");
        }
        if (!"IN_PROGRESS".equals(attempt.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Attempt is already closed: " + attempt.getStatus());
        }
        if (!LocalDateTime.now().isBefore(attempt.getExpiresAt())) {
            Result res = finalizeAttempt(attempt, "AUTO_SUBMITTED");
            return Map.of("autoSubmitted", true, "result", toResultItem(res, true));
        }

        Question q = questionRepository.findById(req.questionId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Question not found"));

        if (!testQuestionRepository.existsByTestIdAndQuestionId(test.getId(), q.getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Question does not belong to this examination");
        }

        String opt = null;
        String text = null;
        if ("MCQ".equalsIgnoreCase(q.getQuestionType())) {
            if (req.selectedOption() == null || req.selectedOption().isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selected option must be A, B, C, or D");
            }
            opt = req.selectedOption().trim().toUpperCase();
            if (!Set.of("A", "B", "C", "D").contains(opt)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selected option must be A, B, C, or D");
            }
        } else {
            text = req.answerText() != null ? req.answerText() : "";
            if (text.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 65535) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Answer exceeds the 65535-byte text limit");
            }
        }

        Answer ans = answerRepository.findByAttemptIdAndQuestionId(attemptId, q.getId())
                .orElseGet(Answer::new);
        ans.setAttempt(attempt);
        ans.setQuestion(q);
        ans.setSelectedOption(opt);
        ans.setAnswerText(text);
        answerRepository.saveAndFlush(ans);

        return Map.of("saved", true, "questionId", q.getId());
    }

    // A second submit may wait on the attempt lock after reading the student.
    // Read the first submitter's committed result once that lock is acquired.
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ExamDto.ResultItem submitAttempt(AuthenticatedUser principal, Long attemptId) {
        Student student = studentAccessGuard.requireStudent(principal);
        Attempt attempt = findAttemptOwnedOrThrow(attemptId, student.getId());

        if (!"IN_PROGRESS".equals(attempt.getStatus())) {
            Result existing = resultRepository.findByAttemptId(attemptId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "Attempt already closed"));
            return toResultItem(existing, true);
        }

        if ("PAUSED".equals(attempt.getTest().getStatus())) {
            throw new ResponseStatusException(HttpStatus.LOCKED, "Wait for the administrator to resume the exam");
        }
        requireStatus(attempt.getTest(), "LIVE");
        String finalStatus = !LocalDateTime.now().isBefore(attempt.getExpiresAt()) ? "AUTO_SUBMITTED" : "SUBMITTED";
        Result res = finalizeAttempt(attempt, finalStatus);
        return toResultItem(res, true);
    }

    @Transactional
    public Map<String, Object> recordViolation(AuthenticatedUser principal, Long attemptId, ExamDto.ViolationRequest req) {
        Student student = studentAccessGuard.requireStudent(principal);
        Attempt attempt = findAttemptOwnedOrThrow(attemptId, student.getId());
        ExamTest test = attempt.getTest();

        if (!"IN_PROGRESS".equals(attempt.getStatus()) || !"LIVE".equals(test.getStatus())) {
            return Map.of(
                    "status", attempt.getStatus(),
                    "violationCount", attempt.getViolationCount(),
                    "maxViolations", test.getMaxViolations(),
                    "disqualified", "DISQUALIFIED".equals(attempt.getStatus())
            );
        }

        if (!LocalDateTime.now().isBefore(attempt.getExpiresAt())) {
            Result result = finalizeAttempt(attempt, "AUTO_SUBMITTED");
            return Map.of("status", attempt.getStatus(), "violationCount", attempt.getViolationCount(),
                    "maxViolations", test.getMaxViolations(), "disqualified", false,
                    "result", toResultItem(result, true));
        }

        Violation v = new Violation();
        v.setAttempt(attempt);
        v.setViolationType(req.violationType().trim().toUpperCase());
        v.setDetails(req.details());
        violationRepository.save(v);

        int count = attempt.getViolationCount() + 1;
        attempt.setViolationCount(count);
        attempt.setLastViolationAt(LocalDateTime.now());
        attempt = attemptRepository.save(attempt);

        boolean disqualified = false;
        ExamDto.ResultItem resultItem = null;
        String warningMessage;

        if (count >= 3) {
            attempt.setReviewStatus("PENDING");
            auditService.log(principal.userId(),"STUDENT","TEST_REVIEW_REQUIRED","ATTEMPT",attemptId.toString(),"Three violations");
            Result res = finalizeAttempt(attempt, "DISQUALIFIED");
            disqualified = true;
            resultItem = toResultItem(res, true);
            warningMessage = "You were disqualified. Contact the admin for a retest.";
        } else {
            int warningsAllowed = Math.max(1, test.getMaxViolations() - 1);
            warningMessage = "Warning " + count + " of " + warningsAllowed + ": "
                    + req.violationType().replace('_', ' ')
                    + " detected. Violation #" + test.getMaxViolations() + " will disqualify and terminate your test.";
        }

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("violationCount", count);
        resp.put("maxViolations", test.getMaxViolations());
        resp.put("warningsRemaining", Math.max(0, (test.getMaxViolations() - 1) - count));
        resp.put("testMode", test.getTestMode());
        resp.put("disqualified", disqualified);
        resp.put("message", warningMessage);
        if (resultItem != null) {
            resp.put("result", resultItem);
        }
        return resp;
    }

    @Transactional(readOnly = true)
    public List<ExamDto.ResultItem> getStudentResults(AuthenticatedUser principal) {
        Student student = studentAccessGuard.requireStudent(principal);
        return resultRepository.findByStudentIdOrderByCreatedAtDesc(student.getId()).stream()
                .filter(r -> published(r.getTest()) || "PRACTICE".equalsIgnoreCase(r.getTest().getTestMode()))
                .map(r -> toResultItem(r, true))
                .toList();
    }

    private void notifyConfirmedStudents(ExamTest test, String title, String msg) {
        List<StudentEvent> eligible = studentEventRepository.findByEventIdAndStatus(test.getEvent().getId(), RegistrationStatus.CONFIRMED);
        for (StudentEvent se : eligible) {
            User u = se.getStudent().getUser();
            if (u != null) {
                Notification n = new Notification();
                n.setUser(u);
                n.setTitle(title);
                n.setMessage(msg);
                notificationRepository.save(n);
            }
        }
    }

    private long computeRemainingExamSeconds(ExamTest test) {
        if ("COMPLETED".equals(test.getStatus()) || "CANCELLED".equals(test.getStatus())) return 0L;
        if (test.getActualStartAt() == null) return test.getDurationMinutes() * 60L;
        LocalDateTime ref = "PAUSED".equals(test.getStatus()) && test.getPausedAt() != null
                ? test.getPausedAt()
                : LocalDateTime.now();
        long elapsed = Math.max(0L, Duration.between(test.getActualStartAt(), ref).getSeconds() - test.getTotalPausedSeconds());
        return Math.max(0L, (test.getDurationMinutes() * 60L) - elapsed);
    }

    private long computeAttemptRemainingSeconds(Attempt attempt, ExamTest test) {
        if (!"IN_PROGRESS".equals(attempt.getStatus())) return 0L;
        LocalDateTime ref = "PAUSED".equals(test.getStatus()) && test.getPausedAt() != null
                ? test.getPausedAt()
                : LocalDateTime.now();
        return Math.max(0L, Duration.between(ref, attempt.getExpiresAt()).getSeconds());
    }

    private Result finalizeAttempt(Attempt attempt, String finalStatus) {
        Optional<Result> existing = resultRepository.findByAttemptId(attempt.getId());
        if (existing.isPresent()) return existing.get();

        attempt.setStatus(finalStatus);
        attempt.setSubmittedAt(LocalDateTime.now());
        attemptRepository.save(attempt);
        return calculateResult(attempt, new Result());
    }

    @Transactional
    public ExamDto.ResultItem gradeAnswer(AuthenticatedUser admin, Long testId, Long resultId,
                                          Long questionId, boolean correct) {
        Result result = resultRepository.findLockedById(resultId)
                .filter(r -> r.getTest().getId().equals(testId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Result not found"));
        if (result.isPassed() != null) throw new ResponseStatusException(HttpStatus.CONFLICT, "Result already final");
        Answer answer = answerRepository.findByAttemptIdAndQuestionId(result.getAttempt().getId(), questionId)
                .filter(this::needsReview)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "Answer is not awaiting review"));
        answer.setManualCorrect(correct);
        auditService.log(admin.userId(), admin.role(), "ANSWER_GRADED", "ANSWER", answer.getId().toString(),
                "Result " + resultId + ", correct=" + correct);
        return toResultItem(calculateResult(result.getAttempt(), result), false);
    }

    private boolean needsReview(Answer answer) {
        Question q = answer.getQuestion();
        return !"MCQ".equalsIgnoreCase(q.getQuestionType())
                && (q.getExpectedOutput() == null || q.getExpectedOutput().isBlank())
                && answer.getAnswerText() != null && !answer.getAnswerText().isBlank()
                && answer.getManualCorrect() == null;
    }

    private Result calculateResult(Attempt attempt, Result result) {
        boolean pending = false;
        List<TestQuestion> tqs = testQuestionRepository.findByTestIdOrderByQuestionOrderAsc(attempt.getTest().getId());
        Map<Long, Answer> answerMap = new HashMap<>();
        for (Answer a : answerRepository.findByAttemptId(attempt.getId())) {
            answerMap.put(a.getQuestion().getId(), a);
        }

        int score = 0;
        int totalMarks = 0;
        int correct = 0;
        int wrong = 0;
        int unanswered = 0;

        for (TestQuestion tq : tqs) {
            Question q = tq.getQuestion();
            totalMarks += q.getMarks();
            Answer ans = answerMap.get(q.getId());
            if ("MCQ".equalsIgnoreCase(q.getQuestionType())) {
                String selected = ans != null ? ans.getSelectedOption() : null;
                if (selected == null || selected.isBlank()) {
                    unanswered++;
                } else if (selected.equalsIgnoreCase(q.getCorrectOption())) {
                    correct++;
                    score += q.getMarks();
                } else {
                    wrong++;
                    score -= q.getNegativeMarks();
                }
            } else {
                String text = ans != null ? ans.getAnswerText() : null;
                if (text == null || text.isBlank()) {
                    unanswered++;
                } else if (q.getExpectedOutput() != null && !q.getExpectedOutput().isBlank()
                        && text.trim().equalsIgnoreCase(q.getExpectedOutput().trim())) {
                    correct++;
                    score += q.getMarks();
                } else if (q.getExpectedOutput() != null && !q.getExpectedOutput().isBlank()) {
                    wrong++;
                } else if (needsReview(ans)) {
                    pending = true;
                } else if (Boolean.TRUE.equals(ans.getManualCorrect())) {
                    correct++;
                    score += q.getMarks();
                } else {
                    wrong++;
                }
            }
        }
        score = Math.max(0, score);

        result.setAttempt(attempt);
        result.setTest(attempt.getTest());
        result.setStudent(attempt.getStudent());
        result.setScore(score);
        result.setTotalMarks(totalMarks);
        result.setCorrectCount(correct);
        result.setWrongCount(wrong);
        result.setUnansweredCount(unanswered);
        boolean disqualified = "DISQUALIFIED".equals(attempt.getStatus());
        result.setPassed(pending && !disqualified ? null : !disqualified && score >= attempt.getTest().getPassingMarks());
        return resultRepository.save(result);
    }

    private ExamDto.AttemptSession buildAttemptSession(Attempt attempt) {
        ExamTest test = attempt.getTest();
        List<TestQuestion> tqs = testQuestionRepository.findByTestIdOrderByQuestionOrderAsc(test.getId());
        List<ExamDto.StudentQuestion> questions = tqs.stream().map(tq -> {
            Question q = tq.getQuestion();
            List<QuestionBankDto.OptionItem> opts = q.getOptions() == null ? List.of() : q.getOptions().stream()
                    .map(o -> new QuestionBankDto.OptionItem(o.getOptionKey(), o.getOptionText()))
                    .toList();
            return new ExamDto.StudentQuestion(
                    q.getId(),
                    tq.getQuestionOrder(),
                    q.getQuestionText(),
                    q.getQuestionType(),
                    q.getDifficulty(),
                    q.getMarks(),
                    q.getStarterCode(),
                    opts
            );
        }).toList();

        Map<Long, String> savedOptions = new HashMap<>();
        Map<Long, String> savedTexts = new HashMap<>();
        for (Answer a : answerRepository.findByAttemptId(attempt.getId())) {
            if (a.getSelectedOption() != null) {
                savedOptions.put(a.getQuestion().getId(), a.getSelectedOption());
            }
            if (a.getAnswerText() != null) {
                savedTexts.put(a.getQuestion().getId(), a.getAnswerText());
            }
        }

        long remaining = computeAttemptRemainingSeconds(attempt, test);
        return new ExamDto.AttemptSession(
                attempt.getId(),
                test.getId(),
                test.getTitle(),
                test.getEvent().getTitle(),
                test.getTestMode(),
                test.getStatus(),
                attempt.getStatus(),
                test.getDurationMinutes(),
                test.getMaxViolations(),
                attempt.getViolationCount(),
                test.isProctoringEnabled(),
                attempt.getStartedAt(),
                attempt.getExpiresAt(),
                remaining,
                savedOptions,
                savedTexts,
                questions
        );
    }

    private static void requireStatus(ExamTest test, String... allowed) {
        if (!Arrays.asList(allowed).contains(test.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Action unavailable for a " + test.getStatus() + " exam");
        }
    }

    private ExamTest findTestOrThrow(Long id) {
        return (org.springframework.transaction.support.TransactionSynchronizationManager.isCurrentTransactionReadOnly()
                ? testRepository.findWithDetailsById(id) : testRepository.findByIdForUpdate(id))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Test not found"));
    }

    private Attempt findAttemptOwnedOrThrow(Long attemptId, Long studentId) {
        Attempt attempt = (org.springframework.transaction.support.TransactionSynchronizationManager.isCurrentTransactionReadOnly()
                ? attemptRepository.findWithDetailsById(attemptId) : attemptRepository.findLockedById(attemptId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Attempt not found"));
        if (!attempt.getStudent().getId().equals(studentId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You do not own this test attempt");
        }
        return attempt;
    }

    private static Map<Long,Long> counts(List<Object[]> rows) {
        Map<Long,Long> result = new HashMap<>();
        for (var row : rows) result.put((Long)row[0],(Long)row[1]);
        return result;
    }

    private List<ExamDto.TestSummary> summaries(List<ExamTest> tests) {
        if (tests.isEmpty()) return List.of();
        var active = counts(registrationRepository.totalsByEvent());
        var confirmed = counts(studentEventRepository.confirmedCounts());
        var attending = counts(attemptRepository.attendingCounts());
        var questions = counts(testQuestionRepository.groupedCounts());
        return tests.stream().map(t -> summary(t,active.getOrDefault(t.getEvent().getId(),0L),
                confirmed.getOrDefault(t.getEvent().getId(),0L),attending.getOrDefault(t.getId(),0L),
                questions.getOrDefault(t.getId(),0L).intValue())).toList();
    }

    private ExamDto.TestSummary toTestSummary(ExamTest t) {
        long regCount = registrationRepository.countByEventIdAndStatusIn(t.getEvent().getId(), ACTIVE_REG_STATUSES);
        long eligibleCount = studentEventRepository.countByEventIdAndStatus(t.getEvent().getId(), RegistrationStatus.CONFIRMED);
        long attendingCount = attemptRepository.countByTestIdAndStatus(t.getId(), "IN_PROGRESS");

        return summary(t,regCount,eligibleCount,attendingCount,(int)testQuestionRepository.countByTestId(t.getId()));
    }

    private ExamDto.TestSummary summary(ExamTest t,long regCount,long eligibleCount,long attendingCount,int questionCount) {
        return new ExamDto.TestSummary(
                t.getId(),
                t.getEvent().getId(),
                t.getEvent().getTitle(),
                t.getQuestionBank().getId(),
                t.getQuestionBank().getTitle(),
                t.getQuestionBank().getStatus(),
                t.getTitle(),
                t.getDescription(),
                t.getTestMode(),
                t.getStatus(),
                t.getDurationMinutes(),
                t.getTotalMarks(),
                t.getPassingMarks(),
                t.getMaxViolations(),
                t.isActive(),
                t.isProctoringEnabled(),
                published(t),
                t.getExamDate(),
                t.getScheduledStartAt(),
                t.getActualStartAt(),
                t.getEndedAt(),
                questionCount,
                regCount,
                eligibleCount,
                attendingCount,
                t.getCapacity(),
                t.getCreatedAt()
        );
    }

    private boolean published(ExamTest test) {
        return "COMPLETED".equals(test.getStatus()) && test.isResultsPublished();
    }

    private ExamDto.ResultItem toResultItem(Result r, boolean maskUnpublishedLive) {
        boolean isLive = "LIVE".equalsIgnoreCase(r.getTest().getTestMode());
        boolean published = published(r.getTest());
        boolean pending = r.isPassed() == null;
        boolean hideScore = pending || (maskUnpublishedLive && isLive && !published);
        List<ExamDto.ManualAnswer> review = pending && !maskUnpublishedLive
                ? answerRepository.findByAttemptId(r.getAttempt().getId()).stream().filter(this::needsReview)
                    .map(a -> new ExamDto.ManualAnswer(a.getQuestion().getId(), a.getQuestion().getQuestionText(),
                            a.getAnswerText(), a.getQuestion().getMarks())).toList()
                : List.of();

        return new ExamDto.ResultItem(
                pending, review,
                r.getId(),
                r.getAttempt().getId(),
                r.getTest().getId(),
                r.getTest().getTitle(),
                r.getTest().getEvent().getTitle(),
                r.getTest().getTestMode(),
                r.getStudent().getName(),
                r.getStudent().getRegisterNo(),
                hideScore ? null : r.getScore(),
                r.getTotalMarks(),
                hideScore ? null : r.getCorrectCount(),
                hideScore ? null : r.getWrongCount(),
                hideScore ? null : r.getUnansweredCount(),
                hideScore ? null : r.isPassed(),
                published,
                r.getAttempt().getStatus(),
                r.getAttempt().getViolationCount(),
                r.getCreatedAt()
        );
    }
}
