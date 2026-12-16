package com.bhc.bootfeet.controller;

import com.bhc.bootfeet.dto.QuestionBankDto;
import com.bhc.bootfeet.security.AuthenticatedUser;
import com.bhc.bootfeet.service.QuestionBankService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/team-lead/question-banks")
@PreAuthorize("hasRole('TEAM_LEAD')")
public class TeamLeadQuestionController {

    private final QuestionBankService questionBankService;

    public TeamLeadQuestionController(QuestionBankService questionBankService) {
        this.questionBankService = questionBankService;
    }

    @GetMapping
    public List<QuestionBankDto.BankSummary> list(@AuthenticationPrincipal AuthenticatedUser principal) {
        return questionBankService.listForTeamLead(principal);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public QuestionBankDto.BankSummary create(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody QuestionBankDto.CreateBankRequest req) {
        return questionBankService.createBank(principal, req);
    }

    @GetMapping("/{id}")
    public Map<String, Object> details(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long id) {
        return questionBankService.getBankDetails(principal, id);
    }

    @PostMapping("/{id}/questions")
    @ResponseStatus(HttpStatus.CREATED)
    public QuestionBankDto.QuestionItem addQuestion(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long id,
            @Valid @RequestBody QuestionBankDto.QuestionRequest req) {
        return questionBankService.addManualQuestion(principal, id, req);
    }

    @DeleteMapping("/{id}/questions/{questionId}")
    public Map<String, String> deleteQuestion(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long id,
            @PathVariable Long questionId) {
        questionBankService.deleteQuestion(principal, id, questionId);
        return Map.of("message", "Question deleted");
    }

    @PostMapping(value = "/{id}/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public QuestionBankDto.ImportResult importFile(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long id,
            @RequestParam("file") MultipartFile file,
            @RequestParam(defaultValue = "false") boolean dryRun) {
        return questionBankService.importQuestions(principal, id, file, dryRun);
    }

    @PostMapping("/{id}/submit")
    public QuestionBankDto.BankSummary submit(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long id) {
        return questionBankService.submitToAdmin(principal, id);
    }
}
