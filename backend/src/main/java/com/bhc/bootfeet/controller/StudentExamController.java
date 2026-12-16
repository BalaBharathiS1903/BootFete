package com.bhc.bootfeet.controller;

import com.bhc.bootfeet.dto.AdminRegistrationDto;
import com.bhc.bootfeet.dto.ExamDto;
import com.bhc.bootfeet.security.AuthenticatedUser;
import com.bhc.bootfeet.service.ExamService;
import com.bhc.bootfeet.service.FileStorageService;
import com.bhc.bootfeet.service.RegistrationService;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/student")
@PreAuthorize("hasRole('STUDENT')")
public class StudentExamController {

    private final ExamService examService;
    private final RegistrationService registrationService;

    public StudentExamController(ExamService examService, RegistrationService registrationService) {
        this.examService = examService;
        this.registrationService = registrationService;
    }

    @GetMapping("/registrations")
    public List<AdminRegistrationDto> registrations(@AuthenticationPrincipal AuthenticatedUser principal) {
        return registrationService.getStudentRegistrations(principal);
    }

    @GetMapping("/registrations/{id}/screenshot")
    public ResponseEntity<byte[]> registrationScreenshot(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long id) {
        FileStorageService.StoredImage img = registrationService.loadStudentScreenshot(principal, id);
        return ResponseEntity.ok()
                .contentType(img.mediaType())
                .cacheControl(CacheControl.noStore())
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + img.filename() + "\"")
                .body(img.bytes());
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
