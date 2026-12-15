package com.bhc.bootfeet.service;

import com.bhc.bootfeet.dto.ExamDto;
import com.bhc.bootfeet.dto.QuestionBankDto;
import com.bhc.bootfeet.entity.*;
import com.bhc.bootfeet.repository.*;
import com.bhc.bootfeet.security.AuthenticatedUser;
import com.bhc.bootfeet.security.StudentAccessGuard;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class ExamService {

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
    private final RegistrationEventRepository registrationEventRepository;
    private final StudentVerificationRepository verificationRepository;
    private final StudentAccessGuard studentAccessGuard;
    private final AuditService auditService;

    public ExamService(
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
            RegistrationEventRepository registrationEventRepository,
            StudentVerificationRepository verificationRepository,
            StudentAccessGuard studentAccessGuard,
            AuditService auditService) {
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
        this.registrationEventRepository = registrationEventRepository;
        this.verificationRepository = verificationRepository;
        this.studentAccessGuard = studentAccessGuard;
        this.auditService = auditService;
    }

    @Transactional
    public ExamDto.TestSummary createTest(AuthenticatedUser admin, ExamDto.CreateTestRequest req) {
        Event event = eventRepository.findById(req.eventId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found"));
        QuestionBank qb = bankRepository.findById(req.questionBankId())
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
        boolean active = Boolean.TRUE.equals(req.active());
        boolean proctoring = req.proctoringEnabled() != null ? req.proctoringEnabled() : "LIVE".equals(mode);

        String initialStatus;
        if (active) {
            initialStatus = "LIVE";
        } else if (req.scheduledStartAt() != null) {
            initialStatus = "SCHEDULED";
        } else {
            initialStatus = "READY";
        }

        User creator = userRepository.findById(admin.userId()).orElseThrow();
        ExamTest test = new ExamTest();
        test.setEvent(event);
        test.setQuestionBank(qb);
        test.setTitle(req.title().trim());
        test.setDescription(req.description());
        test.setTestMode(mode);
        test.setStatus(initialStatus);
        test.setDurationMinutes(duration);
        test.setTotalMarks(totalMarks);
        test.setPassingMarks(passing);
        test.setMaxViolations(maxViol);
        test.setActive(active);
        test.setProctoringEnabled(proctoring);
        test.setExamDate(req.examDate());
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

    @Transactional
    public ExamDto.TestSummary scheduleTest(AuthenticatedUser admin, Long testId, ExamDto.ScheduleTestRequest req) {
        ExamTest test = findTestOrThrow(testId);
        if ("LIVE".equals(test.getStatus()) || "PAUSED".equals(test.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot reschedule an active examination");
        }
        test.setExamDate(req.examDate());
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
    public ExamDto.TestSummary startTest(AuthenticatedUser admin, Long testId) {
        ExamTest test = findTestOrThrow(testId);
        if (!"APPROVED".equals(test.getQuestionBank().getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Question bank must be APPROVED before starting");
        }
        if ("CANCELLED".equals(test.getStatus()) || "COMPLETED".equals(test.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot start a " + test.getStatus() + " examination");
        }

        test.setStatus("LIVE");
        test.setActive(true);
        if (test.getActualStartAt() == null) {
            test.setActualStartAt(LocalDateTime.now());
        }
        test.setPausedAt(null);
        test = testRepository.save(test);

        notifyEligibleStudents(test, "Examination Started: " + test.getTitle(),
                "The examination '" + test.getTitle() + "' for " + test.getEvent().getTitle() + " is now LIVE. You may enter and begin.");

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

        notifyEligibleStudents(test, "Examination Resumed: " + test.getTitle(),
                "The examination '" + test.getTitle() + "' has been resumed by the Administrator.");

        auditService.log(admin.userId(), "ADMIN", "EXAM_RESUMED", "TEST", String.valueOf(testId),
                "Resumed after " + pausedSeconds + "s pause");
        return toTestSummary(test);
    }

    @Transactional
    public ExamDto.TestSummary endTest(AuthenticatedUser admin, Long testId) {
        ExamTest test = findTestOrThrow(testId);
        test.setStatus("COMPLETED");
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
        test.setResultsPublished(true);
        test = testRepository.save(test);

        notifyEligibleStudents(test, "Results Published: " + test.getTitle(),
                "Results for '" + test.getTitle() + "' are now published in your Student Portal.");

        auditService.log(admin.userId(), "ADMIN", "RESULTS_PUBLISHED", "TEST", String.valueOf(testId), test.getTitle());
        return toTestSummary(test);
    }

    @Transactional(readOnly = true)
    public List<ExamDto.TestSummary> listAllTests() {
        return testRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(this::toTestSummary)
                .toList();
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
        long totalEligible = verificationRepository.countByEventIdAndAdminStatus(test.getEvent().getId(), "APPROVED");
        long distinctJoined = attempts.stream().map(a -> a.getStudent().getId()).distinct().count();
        long inProgress = attempts.stream().filter(a -> "IN_PROGRESS".equals(a.getStatus())).count();
        long submitted = attempts.stream().filter(a -> "SUBMITTED".equals(a.getStatus()) || "AUTO_SUBMITTED".equals(a.getStatus())).count();
        long disqualified = attempts.stream().filter(a -> "DISQUALIFIED".equals(a.getStatus())).count();
        long notStarted = Math.max(0, totalEligible - distinctJoined);

        long remainingExamSeconds = computeRemainingExamSeconds(test);

        List<Map<String, Object>> attemptRows = attempts.stream().map(a -> {
            Optional<Result> res = resultRepository.findByAttemptId(a.getId());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("attemptId", a.getId());
            m.put("studentName", a.getStudent().getName());
            m.put("registerNo", a.getStudent().getRegisterNo());
            m.put("status", a.getStatus());
            m.put("violationCount", a.getViolationCount());
            m.put("startedAt", a.getStartedAt());
            m.put("expiresAt", a.getExpiresAt());
            m.put("submittedAt", a.getSubmittedAt());
            m.put("score", res.map(Result::getScore).orElse(null));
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
                .map(this::toResultItem)
                .toList();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getStudentDashboard(AuthenticatedUser principal) {
        Student student = studentAccessGuard.requireStudent(principal);
        List<Long> approvedEventIds = studentAccessGuard.getApprovedEventIds(student);
        List<ExamDto.TestSummary> availableTests = approvedEventIds.isEmpty()
                ? List.of()
                : testRepository.findByEventIdInOrderByCreatedAtDesc(approvedEventIds).stream()
                        .filter(t -> !"DRAFT".equals(t.getStatus()) && !"CANCELLED".equals(t.getStatus()))
                        .map(this::toTestSummary)
                        .toList();

        List<ExamDto.ResultItem> results = resultRepository.findByStudentIdOrderByCreatedAtDesc(student.getId()).stream()
                .filter(r -> r.getTest().isResultsPublished() || "PRACTICE".equalsIgnoreCase(r.getTest().getTestMode()))
                .map(this::toResultItem)
                .toList();

        List<Map<String, Object>> notifications = notificationRepository.findByUserIdOrderByCreatedAtDesc(principal.userId()).stream()
                .limit(10)
                .map(n -> Map.<String, Object>of(
                        "id", n.getId(),
                        "title", n.getTitle(),
                        "message", n.getMessage(),
                        "isRead", n.isRead(),
                        "createdAt", n.getCreatedAt()
                ))
                .toList();

        return Map.of(
                "studentName", student.getName(),
                "registerNo", student.getRegisterNo(),
                "department", student.getDepartment(),
                "approvedEventCount", approvedEventIds.size(),
                "tests", availableTests,
                "results", results,
                "notifications", notifications
        );
    }

    @Transactional
    public ExamDto.AttemptSession startOrResumeAttempt(AuthenticatedUser principal, Long testId) {
        Student student = studentAccessGuard.requireStudent(principal);
        ExamTest test = findTestOrThrow(testId);
        studentAccessGuard.assertEventApproved(student, test.getEvent().getId());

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

        Optional<Attempt> inProgress = attemptRepository.findFirstByStudentIdAndTestIdAndStatusOrderByStartedAtDesc(
                student.getId(), testId, "IN_PROGRESS"
        );

        Attempt attempt;
        if (inProgress.isPresent()) {
            attempt = inProgress.get();
            if (LocalDateTime.now().isAfter(attempt.getExpiresAt())) {
                finalizeAttempt(attempt, "AUTO_SUBMITTED");
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Your previous test attempt expired and was auto-submitted");
            }
        } else {
            if ("LIVE".equalsIgnoreCase(test.getTestMode())
                    && attemptRepository.existsByStudentIdAndTestId(student.getId(), testId)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "LIVE test allows only one attempt");
            }
            LocalDateTime now = LocalDateTime.now();
            attempt = new Attempt();
            attempt.setTest(test);
            attempt.setStudent(student);
            attempt.setStatus("IN_PROGRESS");
            attempt.setStartedAt(now);
            attempt.setExpiresAt(now.plusMinutes(test.getDurationMinutes()));
            attempt.setViolationCount(0);
            attempt = attemptRepository.save(attempt);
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
            resultRepository.findByAttemptId(attemptId).ifPresent(r -> resp.put("result", toResultItem(r)));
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
        if (LocalDateTime.now().isAfter(attempt.getExpiresAt())) {
            Result res = finalizeAttempt(attempt, "AUTO_SUBMITTED");
            return Map.of("autoSubmitted", true, "result", toResultItem(res));
        }

        Question q = questionRepository.findById(req.questionId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Question not found"));

        String opt = req.selectedOption().trim().toUpperCase();
        if (!Set.of("A", "B", "C", "D").contains(opt)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selected option must be A, B, C, or D");
        }

        Answer ans = answerRepository.findByAttemptIdAndQuestionId(attemptId, q.getId())
                .orElseGet(Answer::new);
        ans.setAttempt(attempt);
        ans.setQuestion(q);
        ans.setSelectedOption(opt);
        answerRepository.save(ans);

        return Map.of("saved", true, "questionId", q.getId(), "selectedOption", opt);
    }

    @Transactional
    public ExamDto.ResultItem submitAttempt(AuthenticatedUser principal, Long attemptId) {
        Student student = studentAccessGuard.requireStudent(principal);
        Attempt attempt = findAttemptOwnedOrThrow(attemptId, student.getId());

        if (!"IN_PROGRESS".equals(attempt.getStatus())) {
            Result existing = resultRepository.findByAttemptId(attemptId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "Attempt already closed"));
            return toResultItem(existing);
        }

        String finalStatus = LocalDateTime.now().isAfter(attempt.getExpiresAt()) ? "AUTO_SUBMITTED" : "SUBMITTED";
        Result res = finalizeAttempt(attempt, finalStatus);
        return toResultItem(res);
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
                    "disqualified", "DISQUALIFIED".equals(attempt.getStatus())
            );
        }

        if (!test.isProctoringEnabled()) {
            return Map.of(
                    "violationCount", attempt.getViolationCount(),
                    "maxViolations", test.getMaxViolations(),
                    "testMode", test.getTestMode(),
                    "disqualified", false
            );
        }

        Violation v = new Violation();
        v.setAttempt(attempt);
        v.setViolationType(req.violationType().trim().toUpperCase());
        v.setDetails(req.details());
        violationRepository.save(v);

        int count = attempt.getViolationCount() + 1;
        attempt.setViolationCount(count);
        attempt = attemptRepository.save(attempt);

        boolean isLive = "LIVE".equalsIgnoreCase(test.getTestMode());
        boolean disqualified = false;
        ExamDto.ResultItem resultItem = null;

        if (isLive && count >= test.getMaxViolations()) {
            Result res = finalizeAttempt(attempt, "DISQUALIFIED");
            disqualified = true;
            resultItem = toResultItem(res);
        }

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("violationCount", count);
        resp.put("maxViolations", test.getMaxViolations());
        resp.put("testMode", test.getTestMode());
        resp.put("disqualified", disqualified);
        if (resultItem != null) {
            resp.put("result", resultItem);
        }
        return resp;
    }

    @Transactional(readOnly = true)
    public List<ExamDto.ResultItem> getStudentResults(AuthenticatedUser principal) {
        Student student = studentAccessGuard.requireStudent(principal);
        return resultRepository.findByStudentIdOrderByCreatedAtDesc(student.getId()).stream()
                .filter(r -> r.getTest().isResultsPublished() || "PRACTICE".equalsIgnoreCase(r.getTest().getTestMode()))
                .map(this::toResultItem)
                .toList();
    }

    private void notifyEligibleStudents(ExamTest test, String title, String msg) {
        List<StudentVerification> eligible = verificationRepository.findByEventIdAndAdminStatus(test.getEvent().getId(), "APPROVED");
        for (StudentVerification sv : eligible) {
            User u = sv.getStudent().getUser();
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

        List<TestQuestion> tqs = testQuestionRepository.findByTestIdOrderByQuestionOrderAsc(attempt.getTest().getId());
        Map<Long, String> answerMap = new HashMap<>();
        for (Answer a : answerRepository.findByAttemptId(attempt.getId())) {
            answerMap.put(a.getQuestion().getId(), a.getSelectedOption());
        }

        int score = 0;
        int totalMarks = 0;
        int correct = 0;
        int wrong = 0;
        int unanswered = 0;

        for (TestQuestion tq : tqs) {
            Question q = tq.getQuestion();
            totalMarks += q.getMarks();
            String selected = answerMap.get(q.getId());
            if (selected == null || selected.isBlank()) {
                unanswered++;
            } else if (selected.equalsIgnoreCase(q.getCorrectOption())) {
                correct++;
                score += q.getMarks();
            } else {
                wrong++;
                score -= q.getNegativeMarks();
            }
        }
        score = Math.max(0, score);

        Result result = new Result();
        result.setAttempt(attempt);
        result.setTest(attempt.getTest());
        result.setStudent(attempt.getStudent());
        result.setScore(score);
        result.setTotalMarks(totalMarks);
        result.setCorrectCount(correct);
        result.setWrongCount(wrong);
        result.setUnansweredCount(unanswered);
        result.setPassed(!"DISQUALIFIED".equals(finalStatus) && score >= attempt.getTest().getPassingMarks());
        return resultRepository.save(result);
    }

    private ExamDto.AttemptSession buildAttemptSession(Attempt attempt) {
        ExamTest test = attempt.getTest();
        List<TestQuestion> tqs = testQuestionRepository.findByTestIdOrderByQuestionOrderAsc(test.getId());
        List<ExamDto.StudentQuestion> questions = tqs.stream().map(tq -> {
            Question q = tq.getQuestion();
            List<QuestionBankDto.OptionItem> opts = q.getOptions().stream()
                    .map(o -> new QuestionBankDto.OptionItem(o.getOptionKey(), o.getOptionText()))
                    .toList();
            return new ExamDto.StudentQuestion(
                    q.getId(),
                    tq.getQuestionOrder(),
                    q.getQuestionText(),
                    q.getDifficulty(),
                    q.getMarks(),
                    opts
            );
        }).toList();

        Map<Long, String> saved = new HashMap<>();
        for (Answer a : answerRepository.findByAttemptId(attempt.getId())) {
            saved.put(a.getQuestion().getId(), a.getSelectedOption());
        }

        long remaining = computeAttemptRemainingSeconds(attempt, test);
        return new ExamDto.AttemptSession(
                attempt.getId(),
                test.getId(),
                test.getTitle(),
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
                saved,
                questions
        );
    }

    private ExamTest findTestOrThrow(Long id) {
        return testRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Test not found"));
    }

    private Attempt findAttemptOwnedOrThrow(Long attemptId, Long studentId) {
        Attempt attempt = attemptRepository.findById(attemptId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Attempt not found"));
        if (!attempt.getStudent().getId().equals(studentId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You do not own this test attempt");
        }
        return attempt;
    }

    private ExamDto.TestSummary toTestSummary(ExamTest t) {
        long regCount = registrationEventRepository.countByEventId(t.getEvent().getId());
        long eligibleCount = verificationRepository.countByEventIdAndAdminStatus(t.getEvent().getId(), "APPROVED");
        long attendingCount = attemptRepository.countByTestIdAndStatus(t.getId(), "IN_PROGRESS");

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
                t.isResultsPublished(),
                t.getExamDate(),
                t.getScheduledStartAt(),
                t.getActualStartAt(),
                t.getEndedAt(),
                testQuestionRepository.findByTestIdOrderByQuestionOrderAsc(t.getId()).size(),
                regCount,
                eligibleCount,
                attendingCount,
                t.getCreatedAt()
        );
    }

    private ExamDto.ResultItem toResultItem(Result r) {
        return new ExamDto.ResultItem(
                r.getId(),
                r.getAttempt().getId(),
                r.getTest().getId(),
                r.getTest().getTitle(),
                r.getTest().getEvent().getTitle(),
                r.getTest().getTestMode(),
                r.getStudent().getName(),
                r.getStudent().getRegisterNo(),
                r.getScore(),
                r.getTotalMarks(),
                r.getCorrectCount(),
                r.getWrongCount(),
                r.getUnansweredCount(),
                r.isPassed(),
                r.getAttempt().getStatus(),
                r.getAttempt().getViolationCount(),
                r.getCreatedAt()
        );
    }
}
