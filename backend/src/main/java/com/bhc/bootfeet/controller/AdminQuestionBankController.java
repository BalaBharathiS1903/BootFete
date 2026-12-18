package com.bhc.bootfeet.controller;

import com.bhc.bootfeet.dto.QuestionBankDto;
import com.bhc.bootfeet.security.AuthenticatedUser;
import com.bhc.bootfeet.service.QuestionBankService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/question-banks")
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

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public QuestionBankDto.BankSummary create(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @Valid @RequestBody QuestionBankDto.CreateBankRequest req) {
        return questionBankService.createBank(admin, req);
    }

    @GetMapping("/{id}")
    public Map<String, Object> details(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable Long id) {
        return questionBankService.getBankDetails(admin, id);
    }

    @PostMapping("/{id}/questions")
    @ResponseStatus(HttpStatus.CREATED)
    public QuestionBankDto.QuestionItem addQuestion(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable Long id,
            @Valid @RequestBody QuestionBankDto.QuestionRequest req) {
        return questionBankService.addManualQuestion(admin, id, req);
    }

    @PostMapping(value = "/{id}/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public QuestionBankDto.ImportResult importFile(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable Long id,
            @RequestParam("file") MultipartFile file,
            @RequestParam(defaultValue = "false") boolean dryRun) {
        return questionBankService.importQuestions(admin, id, file, dryRun);
    }

    @PutMapping("/{id}/questions/{questionId}")
    public QuestionBankDto.QuestionItem updateQuestion(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable Long id,
            @PathVariable Long questionId,
            @Valid @RequestBody QuestionBankDto.QuestionRequest req) {
        return questionBankService.updateQuestion(admin, id, questionId, req);
    }

    public record Rename(@jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max=120) String title) {}

    @PutMapping("/{id}")
    public void rename(@AuthenticationPrincipal AuthenticatedUser actor,@PathVariable Long id,@Valid @RequestBody Rename body) {
        questionBankService.changeBank(actor,id,body.title());
    }

    @DeleteMapping("/{id}")
    public void archive(@AuthenticationPrincipal AuthenticatedUser actor,@PathVariable Long id) {
        questionBankService.changeBank(actor,id,null);
    }

    @DeleteMapping("/{id}/questions/{questionId}")
    public Map<String, String> deleteQuestion(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable Long id,
            @PathVariable Long questionId) {
        questionBankService.deleteQuestion(admin, id, questionId);
        return Map.of("message", "Question deleted");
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
