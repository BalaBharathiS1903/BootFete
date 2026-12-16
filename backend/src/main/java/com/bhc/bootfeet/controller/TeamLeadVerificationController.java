package com.bhc.bootfeet.controller;

import com.bhc.bootfeet.dto.VerificationDto;
import com.bhc.bootfeet.entity.TeamLead;
import com.bhc.bootfeet.entity.TeamLeadEvent;
import com.bhc.bootfeet.security.AuthenticatedUser;
import com.bhc.bootfeet.security.EventAccessGuard;
import com.bhc.bootfeet.service.VerificationService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/team-lead")
@PreAuthorize("hasRole('TEAM_LEAD')")
public class TeamLeadVerificationController {

    private final EventAccessGuard eventAccessGuard;
    private final VerificationService verificationService;

    public TeamLeadVerificationController(
            EventAccessGuard eventAccessGuard,
            VerificationService verificationService) {
        this.eventAccessGuard = eventAccessGuard;
        this.verificationService = verificationService;
    }

    @GetMapping("/dashboard")
    @Transactional
    public Map<String, Object> dashboard(@AuthenticationPrincipal AuthenticatedUser principal) {
        TeamLead tl = eventAccessGuard.requireTeamLead(principal);
        List<TeamLeadEvent> assigned = eventAccessGuard.getAssignedEvents(principal);
        List<VerificationDto.VerificationItem> verifications = verificationService.listForTeamLead(principal, null);

        long pending = verifications.stream().filter(v -> "PENDING".equals(v.teamLeadStatus())).count();
        long verified = verifications.stream().filter(v -> "VERIFIED".equals(v.teamLeadStatus())).count();
        long forwarded = verifications.stream().filter(v -> "FORWARDED_TO_ADMIN".equals(v.teamLeadStatus())).count();
        long approved = verifications.stream().filter(v -> "APPROVED".equals(v.adminStatus())).count();

        List<Map<String, Object>> events = assigned.stream()
                .map(tle -> Map.<String, Object>of(
                        "id", tle.getEvent().getId(),
                        "title", tle.getEvent().getTitle(),
                        "eventDate", tle.getEvent().getEventDate().toString(),
                        "eventTime", tle.getEvent().getEventTime(),
                        "venue", tle.getEvent().getVenue()
                ))
                .toList();

        return Map.of(
                "teamLeadName", tl.getName(),
                "assignedEvents", events,
                "totalStudents", verifications.size(),
                "pendingCount", pending,
                "verifiedCount", verified,
                "forwardedCount", forwarded,
                "approvedCount", approved
        );
    }

    @GetMapping("/verifications")
    public List<VerificationDto.VerificationItem> listVerifications(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @RequestParam(required = false) Long eventId) {
        return verificationService.listForTeamLead(principal, eventId);
    }

    @PatchMapping("/verifications/{id}/verify")
    public VerificationDto.VerificationItem verify(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long id,
            @RequestBody(required = false) VerificationDto.ActionRequest body) {
        return verificationService.teamLeadVerify(principal, id, body != null ? body.notes() : null);
    }

    @PatchMapping("/verifications/{id}/reject")
    public VerificationDto.VerificationItem reject(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long id,
            @RequestBody VerificationDto.ActionRequest body) {
        return verificationService.teamLeadReject(principal, id, body != null ? body.notes() : null);
    }

    @PatchMapping("/verifications/{id}/forward")
    public VerificationDto.VerificationItem forward(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long id,
            @RequestBody(required = false) VerificationDto.ActionRequest body) {
        return verificationService.teamLeadForward(principal, id, body != null ? body.notes() : null);
    }

    @GetMapping("/verifications/{id}/messages")
    public List<VerificationDto.MessageItem> getMessages(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long id) {
        return verificationService.getMessages(principal, id);
    }

    @PostMapping("/verifications/{id}/messages")
    public VerificationDto.MessageItem postMessage(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long id,
            @RequestBody VerificationDto.MessageRequest body) {
        return verificationService.postMessage(principal, id, body != null ? body.message() : null);
    }
}
