package com.bhc.bootfeet.controller;

import com.bhc.bootfeet.dto.VerificationDto;
import com.bhc.bootfeet.security.AuthenticatedUser;
import com.bhc.bootfeet.service.VerificationService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/verifications")
@PreAuthorize("hasRole('ADMIN')")
public class AdminVerificationController {

    private final VerificationService verificationService;

    public AdminVerificationController(VerificationService verificationService) {
        this.verificationService = verificationService;
    }

    @GetMapping
    public List<VerificationDto.VerificationItem> listAll(
            @RequestParam(required = false) Long eventId,
            @RequestParam(required = false) String teamLeadStatus,
            @RequestParam(required = false) String adminStatus) {
        return verificationService.listForAdmin(eventId, teamLeadStatus, adminStatus);
    }

    @PatchMapping("/{id}/approve")
    public Map<String, Object> approve(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable Long id,
            @RequestBody(required = false) VerificationDto.ActionRequest body) {
        return verificationService.adminApprove(admin, id, body != null ? body.notes() : null);
    }

    @PostMapping("/{id}/resend-credentials")
    public Map<String, Object> resendCredentials(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable Long id) {
        return verificationService.resendCredentials(admin, id);
    }

    @PatchMapping("/{id}/reject")
    public VerificationDto.VerificationItem reject(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable Long id,
            @RequestBody VerificationDto.ActionRequest body) {
        return verificationService.adminReject(admin, id, body != null ? body.notes() : null);
    }

    @GetMapping("/{id}/messages")
    public List<VerificationDto.MessageItem> getMessages(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable Long id) {
        return verificationService.getMessages(admin, id);
    }

    @PostMapping("/{id}/messages")
    public VerificationDto.MessageItem postMessage(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable Long id,
            @RequestBody VerificationDto.MessageRequest body) {
        return verificationService.postMessage(admin, id, body != null ? body.message() : null);
    }
}
