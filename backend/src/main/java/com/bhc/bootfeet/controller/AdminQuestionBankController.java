package com.bhc.bootfeet.controller;

import com.bhc.bootfeet.dto.QuestionBankDto;
import com.bhc.bootfeet.security.AuthenticatedUser;
import com.bhc.bootfeet.service.QuestionBankService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/question-banks")
@PreAuthorize("hasRole('ADMIN')")
public class AdminQuestionBankController {

    private final QuestionBankService questionBankService;

    public AdminQuestionBankController(QuestionBankService questionBankService) {
        this.questionBankService = questionBankService;
    }

    @GetMapping
    public List<QuestionBankDto.BankSummary> list(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Long eventId) {
        return questionBankService.listForAdmin(status, eventId);
    }

    @GetMapping("/{id}")
    public Map<String, Object> details(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable Long id) {
        return questionBankService.getBankDetails(admin, id);
    }

    @PutMapping("/{id}/questions/{questionId}")
    public QuestionBankDto.QuestionItem updateQuestion(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable Long id,
            @PathVariable Long questionId,
            @Valid @RequestBody QuestionBankDto.QuestionRequest req) {
        return questionBankService.updateQuestion(admin, id, questionId, req);
    }

    @PatchMapping("/{id}/approve")
    public QuestionBankDto.BankSummary approve(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable Long id,
            @RequestBody(required = false) QuestionBankDto.ReviewRequest body) {
        return questionBankService.adminApprove(admin, id, body != null ? body.remarks() : null);
    }

    @PatchMapping("/{id}/reject")
    public QuestionBankDto.BankSummary reject(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable Long id,
            @RequestBody QuestionBankDto.ReviewRequest body) {
        return questionBankService.adminReject(admin, id, body != null ? body.remarks() : null);
    }

    @PatchMapping("/{id}/request-changes")
    public QuestionBankDto.BankSummary requestChanges(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable Long id,
            @RequestBody QuestionBankDto.ReviewRequest body) {
        return questionBankService.adminRequestChanges(admin, id, body != null ? body.remarks() : null);
    }
}
