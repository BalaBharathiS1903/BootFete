package com.bhc.bootfeet.controller;

import com.bhc.bootfeet.dto.AdminDashboardDto;
import com.bhc.bootfeet.dto.ParticipantUpdateRequest;
import com.bhc.bootfeet.dto.RegistrationDto;
import com.bhc.bootfeet.dto.WorkflowDto;
import com.bhc.bootfeet.entity.*;
import com.bhc.bootfeet.repository.*;
import com.bhc.bootfeet.security.AuthenticatedUser;
import com.bhc.bootfeet.service.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
public class AdminRegistrationController {

    public record BroadcastEmailRequest(
            String audience,
            Long eventId,
            @NotBlank(message = "Subject is required") String subject,
            @NotBlank(message = "Message body is required") String message
    ) {}

    private final TeamRepository teams;
    private final StudentRepository students;
    private final RegistrationRepository registrationRepository;
    private final StudentEventRepository studentEventRepository;
    private final EventRepository eventRepository;
    private final UserManagementService userManagement;
    private final RegistrationConflictRepository conflictRepository;
    private final QuestionBankRepository questionBankRepository;
    private final ExamTestRepository examTestRepository;
    private final ResultRepository resultRepository;
    private final RegistrationService registrationService;
    private final RegistrationViewMapper registrationMapper;
    private final ApprovalService approvalService;
    private final EventScheduleService eventScheduleService;
    private final ImportService importService;
    private final EmailService emailService;
    private final ExcelExportService excelExportService;
    private final AuditService auditService;

    public AdminRegistrationController(
            TeamRepository teams, StudentRepository students,
            RegistrationRepository registrationRepository,
            StudentEventRepository studentEventRepository,
            EventRepository eventRepository,
            UserManagementService userManagement,
            RegistrationConflictRepository conflictRepository,
            QuestionBankRepository questionBankRepository,
            ExamTestRepository examTestRepository,
            ResultRepository resultRepository,
            RegistrationService registrationService,
            RegistrationViewMapper registrationMapper,
            ApprovalService approvalService,
            EventScheduleService eventScheduleService,
            ImportService importService,
            EmailService emailService,
            ExcelExportService excelExportService,
            AuditService auditService) {
        this.teams = teams;
        this.students = students;
        this.registrationRepository = registrationRepository;
        this.studentEventRepository = studentEventRepository;
        this.eventRepository = eventRepository;
        this.userManagement = userManagement;
        this.conflictRepository = conflictRepository;
        this.questionBankRepository = questionBankRepository;
        this.examTestRepository = examTestRepository;
        this.resultRepository = resultRepository;
        this.registrationService = registrationService;
        this.registrationMapper = registrationMapper;
        this.approvalService = approvalService;
        this.eventScheduleService = eventScheduleService;
        this.importService = importService;
        this.emailService = emailService;
        this.excelExportService = excelExportService;
        this.auditService = auditService;
    }

    @GetMapping("/dashboard")
    @Transactional(readOnly = true)
    public AdminDashboardDto getDashboard() {
        List<Event> events = eventRepository.findAllByOrderByIdAsc();
        Map<Long,Object[]> totals = new java.util.HashMap<>();
        for (var row : registrationRepository.totalsByEvent()) totals.put((Long)row[0],row);
        Map<Long,Long> qualifiedCounts = new java.util.HashMap<>();
        for (var row : studentEventRepository.qualifiedCounts()) qualifiedCounts.put((Long)row[0],(Long)row[1]);
        List<AdminDashboardDto.EventCount> eventCounts = events.stream()
                .map(ev -> {
                    var row = totals.getOrDefault(ev.getId(),new Object[]{null,0L,0L});
                    long active = (Long)row[1], confirmed = (Long)row[2];
                    long qualified = qualifiedCounts.getOrDefault(ev.getId(),0L);
                    return new AdminDashboardDto.EventCount(
                            ev.getId(), ev.getTitle(), ev.getPrice(), ev.getEventType().name(), active, confirmed, qualified
                    );
                })
                .toList();

        return new AdminDashboardDto(
                registrationRepository.count(),
                registrationRepository.countByStatus(RegistrationStatus.PENDING),
                registrationRepository.countByStatus(RegistrationStatus.CONFIRMED),
                registrationRepository.countByStatus(RegistrationStatus.REJECTED),
                registrationRepository.countByStatus(RegistrationStatus.CANCELLED),
                conflictRepository.countByStatus(ConflictStatus.OPEN),
                eventScheduleService.computeVenueConflictWarnings().size(),
                teams.countByArchivedFalse(),
                students.countByArchivedFalse(),
                studentEventRepository.countByCheckedInTrueAndStatus(RegistrationStatus.CONFIRMED),
                registrationRepository.findTop5ByOrderByCreatedAtDescIdDesc().stream().map(r -> {
                    Team team = r.getTeam();
                    Student leader = team == null ? r.getStudent() : team.getLeader();
                    return new AdminDashboardDto.RecentRegistration(r.getId(), team == null ? null : team.getTeamCode(),
                            leader.getName(), leader.getCollege(), leader.getDepartment(), r.getCreatedAt());
                }).toList(),
                eventCounts
        );
    }

    @GetMapping("/analytics")
    @Transactional(readOnly = true)
    public Map<String, Object> getAnalytics() {
        return Map.of(
                "confirmedRegistrations", registrationRepository.countByStatus(RegistrationStatus.CONFIRMED),
                "pendingApprovals", registrationRepository.countByStatus(RegistrationStatus.PENDING),
                "openConflicts", conflictRepository.countByStatus(ConflictStatus.OPEN),
                "pendingQuestionBanks", questionBankRepository.countByStatus("SUBMITTED_TO_ADMIN"),
                "approvedQuestionBanks", questionBankRepository.countByStatus("APPROVED"),
                "activeTests", examTestRepository.countByActiveTrue(),
                "totalResults", resultRepository.count()
        );
    }

    public record TeamEvent(String title, RegistrationStatus status) {}
    public record TeamRow(Long id, String teamCode, String teamName, String leader, String college,
                          String department, List<String> members, List<TeamEvent> events) {}

    // List complete rosters without paging through registrations or returning contact details.
    @GetMapping(value = "/registrations", params = "view=teams")
    @Transactional(readOnly = true)
    public List<TeamRow> teamDirectory() {
        Map<Long,List<TeamEvent>> events = new java.util.HashMap<>();
        for (Registration r : registrationRepository.findByTeamArchivedFalseOrderByCreatedAtDescIdDesc()) {
            events.computeIfAbsent(r.getTeam().getId(), key -> new java.util.ArrayList<>())
                    .add(new TeamEvent(r.getEvent().getTitle(), r.getStatus()));
        }
        return teams.findByArchivedFalseOrderByCreatedAtDescIdDesc().stream().map(t ->
                new TeamRow(t.getId(), t.getTeamCode(), t.getTeamName(), t.getLeader().getName(),
                        t.getLeader().getCollege(), t.getLeader().getDepartment(),
                        t.getMembers().stream().map(m -> m.getStudent().getName()).sorted().toList(),
                        events.getOrDefault(t.getId(), List.of()))).toList();
    }

    @GetMapping("/registrations")
    public List<RegistrationDto.RegistrationView> listRegistrations(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) Long eventId,
            @RequestParam(required = false) RegistrationSource source,
            @RequestParam(required = false) RegistrationStatus status,
            @RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="50") int size) {
        var request = org.springframework.data.domain.PageRequest.of(Math.max(0,page),Math.max(1,Math.min(size,200)));
        return registrationService.searchForAdmin(eventId,status,source,query,request);
    }

    @PostMapping("/registrations")
    @ResponseStatus(HttpStatus.CREATED)
    public RegistrationDto.RegisterBatchResponse adminCreateRegistration(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @Valid @RequestBody RegistrationDto.RegisterRequest req) {
        return registrationService.register(req, RegistrationSource.MANUAL, admin);
    }

    @PutMapping("/registrations/{id}")
    @Transactional
    public RegistrationDto.RegistrationView updateParticipant(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable Long id,
            @Valid @RequestBody ParticipantUpdateRequest req) {
        Registration reg = approvalService.findRegistrationOrThrow(id);
        Student s = reg.getStudent();
        userManagement.updateStudent(s.getId(),req);

        auditService.log(admin != null ? admin.userId() : null, "ADMIN", "PARTICIPANT_UPDATED",
                "REGISTRATION", String.valueOf(id), "Updated contact info for " + s.getRegisterNo());
        return registrationMapper.toView(reg);
    }

    @PatchMapping("/registrations/{id}/confirm")
    public Map<String,Object> confirm(@AuthenticationPrincipal AuthenticatedUser admin, @PathVariable Long id) {
        return approvalService.confirm(admin,id);
    }

    @PatchMapping("/registrations/{id}/override")
    public Map<String, Object> overrideStatus(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable Long id,
            @Valid @RequestBody WorkflowDto.AdminOverrideRequest req) {
        return approvalService.adminOverrideStatus(admin, id, req.targetStatus(), req.reason());
    }

    @PatchMapping("/registrations/{id}/qualify")
    public RegistrationDto.RegistrationView qualifyFinalist(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable Long id,
            @Valid @RequestBody WorkflowDto.QualifyRequest req) {
        return approvalService.markFinalist(admin, id, req.qualified());
    }

    @PatchMapping("/registrations/{id}/check-in")
    public RegistrationDto.RegistrationView markCheckIn(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable Long id,
            @Valid @RequestBody WorkflowDto.CheckInRequest req) {
        return approvalService.markAttendance(admin, id, req.checkedIn());
    }

    @DeleteMapping("/registrations/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void deleteRegistration(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable Long id) {
        approvalService.deleteEntry(admin,id);
    }

    @GetMapping("/conflicts")
    public List<RegistrationDto.ConflictView> listConflicts(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @RequestParam(required = false) Long eventId) {
        return registrationService.listConflicts(admin, eventId);
    }

    @PostMapping("/conflicts/{id}/resolve")
    public Map<String, Object> resolveConflict(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable Long id,
            @Valid @RequestBody WorkflowDto.ResolveConflictRequest req) {
        return importService.resolveConflict(admin, id, req);
    }

    @PostMapping(value = "/import/csv", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> importCsv(@AuthenticationPrincipal AuthenticatedUser admin,
                                         @RequestParam("file") MultipartFile file,
                                         @RequestParam(defaultValue = "false") boolean dryRun) {
        return recordImport(admin, "CSV", dryRun, importService.importCsvUpload(file, dryRun));
    }

    @PostMapping("/import/google-sheet")
    public Map<String, Object> syncGoogleSheet(@AuthenticationPrincipal AuthenticatedUser admin,
                                               @RequestParam(defaultValue = "false") boolean dryRun) {
        return recordImport(admin, "GOOGLE_SHEET", dryRun, importService.syncGoogleSheet(dryRun));
    }

    private Map<String, Object> recordImport(AuthenticatedUser admin, String source, boolean dryRun,
                                              Map<String, Object> result) {
        auditService.log(admin.userId(), admin.role(), dryRun ? "IMPORT_PREVIEW" : "IMPORT_COMPLETED",
                "REGISTRATION", source, "Rows " + result.get(dryRun ? "wouldImportCount" : "importedCount")
                        + ", conflicts " + result.get("conflictCount"));
        return result;
    }

    @GetMapping("/email/status")
    public Map<String, Object> getEmailStatus() {
        return emailService.getMailStatus();
    }

    @PostMapping("/email/broadcast")
    public Map<String, Object> broadcastEmail(@Valid @RequestBody BroadcastEmailRequest body) {
        return emailService.broadcastEmail(body.audience(), body.eventId(), body.subject(), body.message());
    }

    @GetMapping("/registrations/export")
    public ResponseEntity<byte[]> exportToExcel(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) Long eventId,
            @RequestParam(required = false) RegistrationSource source,
            @RequestParam(required = false) RegistrationStatus status) throws IOException {
        List<Registration> filtered = registrationService.searchEntitiesForExport(eventId, status, source, query);
        byte[] bytes = excelExportService.exportRegistrations(filtered);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=bootfete-registrations.xlsx")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(bytes);
    }

    @GetMapping("/audit-logs")
    public List<AuditLog> listAuditLogs() {
        return auditService.listRecentLogs();
    }

    @GetMapping("/audit-logs/overrides")
    public List<AuditLog> listOverrideLogs() {
        return auditService.listOverrides();
    }
}
