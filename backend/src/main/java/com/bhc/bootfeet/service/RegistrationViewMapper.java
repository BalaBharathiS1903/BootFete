package com.bhc.bootfeet.service;

import com.bhc.bootfeet.dto.EventDto;
import com.bhc.bootfeet.dto.RegistrationDto;
import com.bhc.bootfeet.entity.*;
import com.bhc.bootfeet.repository.StudentEventRepository;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.*;

@Component
public class RegistrationViewMapper {

    private final StudentEventRepository studentEventRepository;

    public RegistrationViewMapper(StudentEventRepository studentEventRepository) {
        this.studentEventRepository = studentEventRepository;
    }

    public RegistrationDto.RegistrationView toView(Registration r) {
        return toView(r,studentEventRepository.findByRegistrationId(r.getId()));
    }

    public List<RegistrationDto.RegistrationView> views(List<Registration> rows) {
        if (rows.isEmpty()) return List.of();
        var groups = studentEventRepository.findByRegistrationIdIn(rows.stream().map(Registration::getId).toList())
                .stream().collect(java.util.stream.Collectors.groupingBy(se -> se.getRegistration().getId()));
        return rows.stream().map(row -> toView(row,groups.getOrDefault(row.getId(),List.of()))).toList();
    }

    public static String phone(String value) {
        var auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        if (value == null || (auth != null && auth.getAuthorities().stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()))))
            return value;
        return "••••••" + value.substring(Math.max(0,value.length()-4));
    }

    private RegistrationDto.RegistrationView toView(Registration r, List<StudentEvent> regLinks) {
        Map<Long, Boolean> qualifiedByStudent = new HashMap<>();
        Map<Long, Boolean> checkedInByStudent = new HashMap<>();
        boolean anyQualified = false;
        boolean anyCheckedIn = false;
        LocalDateTime latestCheckIn = null;
        for (StudentEvent se : regLinks) {
            qualifiedByStudent.put(se.getStudent().getId(), se.isQualified());
            checkedInByStudent.put(se.getStudent().getId(), se.isCheckedIn());
            if (se.isQualified()) {
                anyQualified = true;
            }
            if (se.isCheckedIn()) {
                anyCheckedIn = true;
                if (se.getCheckedInAt() != null && (latestCheckIn == null || se.getCheckedInAt().isAfter(latestCheckIn))) {
                    latestCheckIn = se.getCheckedInAt();
                }
            }
        }

        List<RegistrationDto.TeamMemberView> memberViews = List.of();
        if (r.getTeam() != null && r.getTeam().getMembers() != null) {
            memberViews = r.getTeam().getMembers().stream()
                    .map(tm -> {
                        Student ms = tm.getStudent();
                        return new RegistrationDto.TeamMemberView(
                                ms.getId(),
                                ms.getRegisterNo(),
                                ms.getName(),
                                ms.getDepartment(),
                                ms.getCollege(),
                                ms.getYear(),
                                ms.getEmail(),
                                phone(ms.getPhone()),
                                tm.isLeader(),
                                Boolean.TRUE.equals(qualifiedByStudent.get(ms.getId())),
                                Boolean.TRUE.equals(checkedInByStudent.get(ms.getId())),
                                ms.getUser() != null && !ms.getUser().getUsername().startsWith("pending-") ? ms.getUser().getUsername() : null
                        );
                    })
                    .toList();
        }

        Event ev = r.getEvent();
        Student st = r.getStudent();
        Team tm = r.getTeam();
        List<EventDto.RoundView> rounds = ev.getRounds() == null ? List.of() : ev.getRounds().stream()
                .map(EventDto.RoundView::fromEntity)
                .toList();

        return new RegistrationDto.RegistrationView(
                r.getId(),
                r.getRegistrationCode(),
                ev.getId(),
                ev.getTitle(), ev.getPrice(),
                ev.getEventType(),
                st.getId(),
                st.getRegisterNo(),
                st.getName(),
                st.getCollege(),
                st.getDepartment(),
                r.getDepartmentShift(),
                regLinks.stream().filter(link -> link.getEventDetails() != null)
                        .map(link -> new RegistrationDto.ParticipantDetail(link.getStudent().getName(), link.getEventDetails()))
                        .toList(),
                st.getYear(),
                st.getEmail(),
                phone(st.getPhone()),
                tm != null ? tm.getId() : null,
                tm != null ? tm.getTeamCode() : null,
                tm != null ? tm.getTeamName() : null,
                null, // Team access belongs only in the original registration receipt.
                memberViews,
                rounds,
                r.getStatus(),
                r.getSource(),
                r.getNotes(),
                r.getRejectionReason(),
                r.isNotifyStudent(),
                r.getOverrideReason(),
                r.getOverrideBy() != null ? r.getOverrideBy().getUsername() : null,
                r.isEmailSent(),
                anyQualified,
                anyCheckedIn,
                latestCheckIn,
                st.getUser() != null && !st.getUser().getUsername().startsWith("pending-") ? st.getUser().getUsername() : null,
                r.getConfirmedAt(),
                r.getCancelledAt(),
                r.getCreatedAt()
        );
    }

    public RegistrationDto.ConflictView toConflictView(RegistrationConflict c) {
        return new RegistrationDto.ConflictView(
                c.getId(),
                c.getEvent() != null ? c.getEvent().getId() : null,
                c.getEvent() != null ? c.getEvent().getTitle() : null,
                c.getEventTitleRaw(),
                c.getSource(),
                c.getStudentName(),
                c.getRegisterNo(),
                c.getEmail(),
                phone(c.getPhone()),
                c.getDepartment(),
                c.getCollege(),
                c.getYear(),
                c.getTeamName(),
                c.getMembersJson(),
                c.getConflictReason(),
                c.getStatus(),
                c.getResolvedBy() != null ? c.getResolvedBy().getUsername() : null,
                c.getResolvedAt(),
                c.getCreatedAt()
        );
    }
}
