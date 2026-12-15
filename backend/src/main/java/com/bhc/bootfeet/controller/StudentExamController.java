package com.bhc.bootfeet.controller;

import com.bhc.bootfeet.dto.ExamDto;
import com.bhc.bootfeet.security.AuthenticatedUser;
import com.bhc.bootfeet.service.ExamService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/student")
public class StudentExamController {

    private final ExamService examService;

    public StudentExamController(ExamService examService) {
        this.examService = examService;
    }

    @GetMapping("/dashboard")
    public Map<String, Object> dashboard(@AuthenticationPrincipal AuthenticatedUser principal) {
        return examService.getStudentDashboard(principal);
    }

    @PostMapping("/tests/{testId}/start")
    public ExamDto.AttemptSession startTest(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long testId) {
        return examService.startOrResumeAttempt(principal, testId);
    }

    @GetMapping("/attempts/{attemptId}/status")
    public Map<String, Object> attemptStatus(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long attemptId) {
        return examService.getAttemptStatus(principal, attemptId);
    }

    @PutMapping("/attempts/{attemptId}/answer")
    public Map<String, Object> saveAnswer(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long attemptId,
            @Valid @RequestBody ExamDto.SaveAnswerRequest req) {
        return examService.saveAnswer(principal, attemptId, req);
    }

    @PostMapping("/attempts/{attemptId}/submit")
    public ExamDto.ResultItem submitAttempt(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long attemptId) {
        return examService.submitAttempt(principal, attemptId);
    }

    @PostMapping("/attempts/{attemptId}/violations")
    public Map<String, Object> recordViolation(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long attemptId,
            @Valid @RequestBody ExamDto.ViolationRequest req) {
        return examService.recordViolation(principal, attemptId, req);
    }

    @GetMapping("/results")
    public List<ExamDto.ResultItem> results(@AuthenticationPrincipal AuthenticatedUser principal) {
        return examService.getStudentResults(principal);
    }
}
