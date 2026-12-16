package com.bhc.bootfeet.controller;

import com.bhc.bootfeet.dto.TeamLeadDto;
import com.bhc.bootfeet.entity.*;
import com.bhc.bootfeet.repository.*;
import com.bhc.bootfeet.security.AuthenticatedUser;
import com.bhc.bootfeet.service.AuditService;
import com.bhc.bootfeet.service.EmailService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/team-leads")
@PreAuthorize("hasRole('ADMIN')")
public class AdminTeamLeadController {

    private static final String TEMP_PASS_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789@#!";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final TeamLeadRepository teamLeadRepository;
    private final TeamLeadEventRepository teamLeadEventRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final EventRepository eventRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;
    private final EmailService emailService;

    public AdminTeamLeadController(
            TeamLeadRepository teamLeadRepository,
            TeamLeadEventRepository teamLeadEventRepository,
            UserRepository userRepository,
            RoleRepository roleRepository,
            EventRepository eventRepository,
            PasswordEncoder passwordEncoder,
            AuditService auditService,
            EmailService emailService) {
        this.teamLeadRepository = teamLeadRepository;
        this.teamLeadEventRepository = teamLeadEventRepository;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.eventRepository = eventRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
        this.emailService = emailService;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<TeamLeadDto.Response> listAll() {
        List<TeamLead> leads = teamLeadRepository.findAll();
        if (leads.isEmpty()) return List.of();
        List<Long> tlIds = leads.stream().map(TeamLead::getId).toList();
        java.util.Map<Long, List<TeamLeadDto.EventRef>> byLead = new java.util.HashMap<>();
        for (TeamLeadEvent tle : teamLeadEventRepository.findByTeamLeadIdIn(tlIds)) {
            byLead.computeIfAbsent(tle.getTeamLead().getId(), k -> new java.util.ArrayList<>())
                    .add(new TeamLeadDto.EventRef(tle.getEvent().getId(), tle.getEvent().getTitle()));
        }
        return leads.stream()
                .map(tl -> new TeamLeadDto.Response(
                        tl.getId(),
                        tl.getUser().getId(),
                        tl.getName(),
                        tl.getUser().getUsername(),
                        tl.getUser().getEmail(),
                        tl.getStaffCode(),
                        tl.getDepartment(),
                        tl.getPhone(),
                        tl.isActive(),
                        byLead.getOrDefault(tl.getId(), List.of())
                ))
                .toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public TeamLeadDto.Response create(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @Valid @RequestBody TeamLeadDto.CreateRequest req) {
        String username = req.username().trim();
        String email = req.email().trim().toLowerCase();

        if (userRepository.existsByUsernameIgnoreCase(username)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Username already exists: " + username);
        }
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already exists: " + email);
        }

        Role tlRole = roleRepository.findByName(RoleName.TEAM_LEAD)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "TEAM_LEAD role missing"));

        String rawPassword;
        boolean generated = false;
        if (req.password() != null && !req.password().isBlank()) {
            String trimmed = req.password().trim();
            if (trimmed.length() < 8) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Initial password must be at least 8 characters");
            }
            rawPassword = trimmed;
        } else {
            if (!emailService.isMailConfigured()) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Initial password is required when email delivery is not configured"
                );
            }
            rawPassword = generateRandomPassword();
            generated = true;
        }

        User user = new User();
        user.setUsername(username);
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(rawPassword));
        user.setRole(tlRole);
        user.setActive(true);
        user.setMustChangePassword(true);
        user = userRepository.save(user);

        TeamLead tl = new TeamLead();
        tl.setUser(user);
        tl.setName(req.name().trim());
        tl.setStaffCode(req.staffCode() != null ? req.staffCode().trim() : null);
        tl.setDepartment(req.department() != null ? req.department().trim() : "MCA");
        tl.setPhone(req.phone() != null ? req.phone().trim() : null);
        tl.setActive(true);
        tl = teamLeadRepository.save(tl);

        replaceEventAssignments(tl, req.eventIds(), admin != null ? admin.userId() : null);

        if (generated) {
            emailService.sendStaffCredentialsSync(email, tl.getName(), username, rawPassword);
        }

        auditService.log(
                admin != null ? admin.userId() : null, "ADMIN",
                "TEAM_LEAD_CREATED", "TEAM_LEAD", String.valueOf(tl.getId()),
                "Created team lead " + tl.getName() + " (" + username + ")"
        );
        return toResponse(tl);
    }

    @PutMapping("/{id}")
    @Transactional
    public TeamLeadDto.Response update(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable Long id,
            @Valid @RequestBody TeamLeadDto.UpdateRequest req) {
        TeamLead tl = teamLeadRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Team lead not found"));

        tl.setName(req.name().trim());
        tl.setStaffCode(req.staffCode() != null ? req.staffCode().trim() : tl.getStaffCode());
        tl.setDepartment(req.department() != null ? req.department().trim() : tl.getDepartment());
        tl.setPhone(req.phone() != null ? req.phone().trim() : tl.getPhone());
        if (req.active() != null) {
            tl.setActive(req.active());
            tl.getUser().setActive(req.active());
            if (!req.active()) {
                tl.getUser().setTokenVersion(tl.getUser().getTokenVersion() + 1);
            }
            userRepository.save(tl.getUser());
        }
        tl = teamLeadRepository.save(tl);

        if (req.eventIds() != null) {
            replaceEventAssignments(tl, req.eventIds(), admin != null ? admin.userId() : null);
        }

        auditService.log(
                admin != null ? admin.userId() : null, "ADMIN",
                "TEAM_LEAD_UPDATED", "TEAM_LEAD", String.valueOf(tl.getId()),
                "Updated team lead " + tl.getName()
        );
        return toResponse(tl);
    }

    @PatchMapping("/{id}/toggle-active")
    @Transactional
    public TeamLeadDto.Response toggleActive(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable Long id) {
        TeamLead tl = teamLeadRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Team lead not found"));
        boolean next = !tl.isActive();
        tl.setActive(next);
        tl.getUser().setActive(next);
        if (!next) {
            tl.getUser().setTokenVersion(tl.getUser().getTokenVersion() + 1);
        }
        userRepository.save(tl.getUser());
        tl = teamLeadRepository.save(tl);

        auditService.log(
                admin != null ? admin.userId() : null, "ADMIN",
                "TEAM_LEAD_TOGGLED", "TEAM_LEAD", String.valueOf(tl.getId()),
                "Active=" + next
        );
        return toResponse(tl);
    }

    @PutMapping("/{id}/events")
    @Transactional
    public TeamLeadDto.Response assignEvents(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable Long id,
            @RequestBody Map<String, List<Long>> body) {
        TeamLead tl = teamLeadRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Team lead not found"));
        List<Long> eventIds = body.getOrDefault("eventIds", List.of());
        replaceEventAssignments(tl, eventIds, admin != null ? admin.userId() : null);

        auditService.log(
                admin != null ? admin.userId() : null, "ADMIN",
                "TEAM_LEAD_EVENTS_ASSIGNED", "TEAM_LEAD", String.valueOf(tl.getId()),
                "Assigned eventIds=" + eventIds
        );
        return toResponse(tl);
    }

    private void replaceEventAssignments(TeamLead tl, List<Long> eventIds, Long assignedBy) {
        teamLeadEventRepository.deleteByTeamLeadId(tl.getId());
        if (eventIds == null || eventIds.isEmpty()) return;

        List<Event> events = eventRepository.findAllById(eventIds.stream().distinct().toList());
        if (events.size() != eventIds.stream().distinct().count()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "One or more event IDs do not exist");
        }
        for (Event ev : events) {
            TeamLeadEvent tle = new TeamLeadEvent();
            tle.setTeamLead(tl);
            tle.setEvent(ev);
            tle.setAssignedBy(assignedBy);
            teamLeadEventRepository.save(tle);
        }
    }

    private TeamLeadDto.Response toResponse(TeamLead tl) {
        List<TeamLeadDto.EventRef> assigned = teamLeadEventRepository.findByTeamLeadId(tl.getId()).stream()
                .map(tle -> new TeamLeadDto.EventRef(tle.getEvent().getId(), tle.getEvent().getTitle()))
                .toList();
        return new TeamLeadDto.Response(
                tl.getId(),
                tl.getUser().getId(),
                tl.getName(),
                tl.getUser().getUsername(),
                tl.getUser().getEmail(),
                tl.getStaffCode(),
                tl.getDepartment(),
                tl.getPhone(),
                tl.isActive(),
                assigned
        );
    }

    private String generateRandomPassword() {
        StringBuilder sb = new StringBuilder(12);
        for (int i = 0; i < 12; i++) {
            sb.append(TEMP_PASS_CHARS.charAt(RANDOM.nextInt(TEMP_PASS_CHARS.length())));
        }
        return sb.toString();
    }
}
