package com.bhc.bootfeet.controller;

import com.bhc.bootfeet.dto.ExamDto;
import com.bhc.bootfeet.security.AuthenticatedUser;
import com.bhc.bootfeet.service.ExamService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/tests")
@PreAuthorize("hasRole('ADMIN')")
public class AdminTestController {

    private final ExamService examService;

    public AdminTestController(ExamService examService) {
        this.examService = examService;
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

    @GetMapping("/{id}/live-monitor")
    public Map<String, Object> liveMonitor(@PathVariable Long id) {
        return examService.getLiveMonitor(id);
    }

    @GetMapping("/{id}/results")
    public List<ExamDto.ResultItem> results(@PathVariable Long id) {
        return examService.getTestResults(id);
    }
}
