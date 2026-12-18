package com.bhc.bootfeet.controller;

import com.bhc.bootfeet.dto.ExamDto;
import com.bhc.bootfeet.security.AuthenticatedUser;
import com.bhc.bootfeet.service.ExamService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/tests")
public class AdminTestController {

    private final ExamService examService;

    public AdminTestController(ExamService examService) {
        this.examService = examService;
    }

    @GetMapping("/retests")
    public List<Map<String,Object>> retests(@RequestParam(defaultValue="0") int page) {
        return examService.retests(page);
    }

    @GetMapping
    public List<ExamDto.TestSummary> listAll() {
        return examService.listAllTests();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ExamDto.TestSummary create(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @Valid @RequestBody ExamDto.CreateTestRequest req) {
        return examService.createTest(admin, req);
    }

    @PatchMapping("/{id}/schedule")
    public ExamDto.TestSummary schedule(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable Long id,
            @Valid @RequestBody ExamDto.ScheduleTestRequest req) {
        return examService.scheduleTest(admin, id, req);
    }

    public record Edit(@jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max=120) String title,
            @jakarta.validation.constraints.Size(max=3000) String description,
            @jakarta.validation.constraints.Min(1) int durationMinutes) {}

    @PutMapping("/{id}")
    public void edit(@AuthenticationPrincipal AuthenticatedUser actor, @PathVariable Long id, @Valid @RequestBody Edit req) {
        examService.edit(actor,id,req.title(),req.description(),req.durationMinutes());
    }

    @DeleteMapping("/{id}")
    public void delete(@AuthenticationPrincipal AuthenticatedUser actor, @PathVariable Long id) {
        examService.cancelTest(actor,id);
    }

    @PostMapping("/{id}/start")
    public ExamDto.TestSummary start(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable Long id) {
        return examService.startTest(admin, id);
    }

    @PostMapping("/{id}/pause")
    public ExamDto.TestSummary pause(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable Long id) {
        return examService.pauseTest(admin, id);
    }

    @PostMapping("/{id}/resume")
    public ExamDto.TestSummary resume(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable Long id) {
        return examService.resumeTest(admin, id);
    }

    @PostMapping("/{id}/end")
    public ExamDto.TestSummary end(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable Long id) {
        return examService.endTest(admin, id);
    }

    @PostMapping("/{id}/cancel")
    public ExamDto.TestSummary cancel(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable Long id) {
        return examService.cancelTest(admin, id);
    }

    @PostMapping("/{id}/publish-results")
    public ExamDto.TestSummary publishResults(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable Long id) {
        return examService.publishResults(admin, id);
    }

    @PatchMapping("/{id}/toggle-active")
    public ExamDto.TestSummary toggleActive(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable Long id) {
        return examService.toggleTestActive(admin, id);
    }

    @PostMapping("/attempts/{attemptId}/decision")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void decide(@PathVariable Long attemptId, @AuthenticationPrincipal AuthenticatedUser admin,
                       @Valid @RequestBody ExamDto.ReviewRequest request) {
        examService.decide(admin,attemptId,request);
    }

    @GetMapping("/{id}/live-monitor")
    public Map<String, Object> liveMonitor(@PathVariable Long id) {
        return examService.getLiveMonitor(id);
    }

    @PutMapping("/{id}/results/{resultId}/answers/{questionId}")
    public ExamDto.ResultItem grade(@AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable Long id, @PathVariable Long resultId, @PathVariable Long questionId,
            @Valid @RequestBody ExamDto.GradeRequest request) {
        return examService.gradeAnswer(admin, id, resultId, questionId, request.correct());
    }

    @GetMapping("/{id}/results")
    public List<ExamDto.ResultItem> results(@PathVariable Long id) {
        return examService.getTestResults(id);
    }
}
