package com.bhc.bootfeet.controller;

import com.bhc.bootfeet.dto.EventDto;
import com.bhc.bootfeet.dto.RegistrationDto;
import com.bhc.bootfeet.dto.WorkflowDto;
import com.bhc.bootfeet.entity.*;
import com.bhc.bootfeet.repository.RegistrationConflictRepository;
import com.bhc.bootfeet.security.AuthenticatedUser;
import com.bhc.bootfeet.security.EventAccessGuard;
import com.bhc.bootfeet.service.ApprovalService;
import com.bhc.bootfeet.service.EventScheduleService;
import com.bhc.bootfeet.service.RegistrationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/event-lead")
public class EventLeadController {

    private final com.bhc.bootfeet.service.ExamService exams;
    private final com.bhc.bootfeet.service.ExcelExportService excel;
    private final EventAccessGuard eventAccessGuard;
    private final EventScheduleService eventScheduleService;
    private final RegistrationService registrationService;
    private final ApprovalService approvalService;
    private final RegistrationConflictRepository conflictRepository;

    public EventLeadController(
            com.bhc.bootfeet.service.ExamService exams,
            com.bhc.bootfeet.service.ExcelExportService excel,
            EventAccessGuard eventAccessGuard,
            EventScheduleService eventScheduleService,
            RegistrationService registrationService,
            ApprovalService approvalService,
            RegistrationConflictRepository conflictRepository) {
        this.exams = exams;
        this.excel = excel;
        this.eventAccessGuard = eventAccessGuard;
        this.eventScheduleService = eventScheduleService;
        this.registrationService = registrationService;
        this.approvalService = approvalService;
        this.conflictRepository = conflictRepository;
    }

    private Long eventId(AuthenticatedUser actor) {
        return eventAccessGuard.requireEventLeadAssignedEvent(actor).getId();
    }

    @GetMapping("/tests")
    public List<com.bhc.bootfeet.dto.ExamDto.TestSummary> tests(@AuthenticationPrincipal AuthenticatedUser actor) {
        return exams.eventTests(eventId(actor));
    }

    @GetMapping("/tests/{id}/results")
    public List<com.bhc.bootfeet.dto.ExamDto.ResultItem> results(@AuthenticationPrincipal AuthenticatedUser actor, @PathVariable Long id) {
        return exams.eventResults(eventId(actor),id);
    }

    @GetMapping("/retests")
    public List<Map<String,Object>> retests(@AuthenticationPrincipal AuthenticatedUser actor,
                                            @RequestParam(defaultValue="0") int page) {
        return exams.retestPage(eventId(actor),page);
    }

    public record Retest(@jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max=1000) String reason) {}

    @PostMapping("/retests/{id}")
    public void request(@AuthenticationPrincipal AuthenticatedUser actor, @PathVariable Long id, @Valid @RequestBody Retest input) {
        exams.requestRetest(actor,eventId(actor),id,input.reason());
    }

    @GetMapping("/dashboard")
    public Map<String, Object> dashboard(@AuthenticationPrincipal AuthenticatedUser principal) {
        User lead = eventAccessGuard.requireActiveUser(principal, RoleName.EVENT_HEAD);
        Event assigned = eventAccessGuard.requireEventLeadAssignedEvent(principal);
        EventDto.EventView eventView = eventScheduleService.getEventView(assigned.getId());
        List<RegistrationDto.RegistrationView> regs = registrationService.listForEventRole(principal, null);

        long pending = regs.stream().filter(r -> r.status() == RegistrationStatus.PENDING).count();
        long confirmed = regs.stream().filter(r -> r.status() == RegistrationStatus.CONFIRMED).count();
        long qualified = regs.stream().filter(RegistrationDto.RegistrationView::qualified).count();
        long checkedIn = regs.stream().filter(RegistrationDto.RegistrationView::checkedIn).count();
        long openConflicts = conflictRepository.countByEventIdAndStatus(assigned.getId(), ConflictStatus.OPEN);

        Map<String, Object> summary = new java.util.LinkedHashMap<>();
        summary.put("eventHeadName", lead.getFullName() != null ? lead.getFullName() : lead.getUsername());
        summary.put("assignedEvent", eventView);
        summary.put("totalRegistrations", regs.size());
        summary.put("pendingCount", pending);
        summary.put("confirmedCount", confirmed);
        summary.put("qualifiedCount", qualified);
        summary.put("checkedInCount", checkedIn);
        summary.put("openConflictsCount", openConflicts);
        return summary;
    }

    @GetMapping("/registrations")
    public List<RegistrationDto.RegistrationView> listRegistrations(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @RequestParam(required = false) RegistrationStatus status) {
        return registrationService.listForEventRole(principal, status);
    }

    @GetMapping("/registrations/export")
    public org.springframework.http.ResponseEntity<byte[]> export(@AuthenticationPrincipal AuthenticatedUser actor)
            throws java.io.IOException {
        var rows = registrationService.searchEntitiesForExport(eventId(actor),null,null,null);
        return org.springframework.http.ResponseEntity.ok()
                .header("Content-Disposition","attachment; filename=event-registrations.xlsx")
                .contentType(org.springframework.http.MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(excel.exportRegistrations(rows));
    }

    public record Batch(@jakarta.validation.constraints.NotEmpty @jakarta.validation.constraints.Size(max=100)
                        List<@jakarta.validation.constraints.NotNull Long> ids) {}

    @PostMapping("/registrations/bulk-confirm")
    @org.springframework.transaction.annotation.Transactional
    public Map<String,Integer> bulkConfirm(@AuthenticationPrincipal AuthenticatedUser actor,@Valid @RequestBody Batch body) {
        var ids = new java.util.TreeSet<>(body.ids());
        for (Long id : ids) approvalService.confirm(actor,id);
        return Map.of("confirmed",ids.size());
    }

    @PostMapping("/registrations/manual")
    @ResponseStatus(HttpStatus.CREATED)
    public RegistrationDto.RegisterBatchResponse addManualRegistration(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody RegistrationDto.RegisterRequest req) {
        return registrationService.registerFromEventLead(principal, req);
    }

    @PatchMapping("/registrations/{id}/approve")
    public Map<String,Object> approve(@AuthenticationPrincipal AuthenticatedUser actor, @PathVariable Long id) {
        return approvalService.confirm(actor,id);
    }

    @PatchMapping("/registrations/{id}/reject")
    public RegistrationDto.RegistrationView reject(@AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable Long id, @Valid @RequestBody WorkflowDto.RejectRequest body) {
        return approvalService.rejectByHead(actor,id,body.reason(),!Boolean.FALSE.equals(body.notifyStudent()));
    }

    @PatchMapping("/registrations/{id}/cancel")
    public RegistrationDto.RegistrationView cancelRegistration(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long id,
            @RequestBody(required = false) WorkflowDto.CancelRequest body) {
        return approvalService.cancelByEventLead(principal, id, body != null ? body.reason() : null);
    }

    @PatchMapping("/registrations/{id}/qualify")
    public RegistrationDto.RegistrationView qualifyFinalist(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long id,
            @Valid @RequestBody WorkflowDto.QualifyRequest body) {
        return approvalService.markFinalist(principal, id, body.qualified());
    }

    @PatchMapping("/registrations/{id}/check-in")
    public RegistrationDto.RegistrationView markCheckIn(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable Long id,
            @Valid @RequestBody WorkflowDto.CheckInRequest body) {
        return approvalService.markAttendance(principal, id, body.checkedIn());
    }

    @GetMapping("/conflicts")
    public List<RegistrationDto.ConflictView> listConflicts(@AuthenticationPrincipal AuthenticatedUser principal) {
        return registrationService.listConflicts(principal, null);
    }
}
