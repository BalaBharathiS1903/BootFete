package com.bhc.bootfeet.controller;

import com.bhc.bootfeet.entity.*;
import com.bhc.bootfeet.dto.ParticipantUpdateRequest;
import com.bhc.bootfeet.service.UserManagementService;
import com.bhc.bootfeet.repository.*;
import com.bhc.bootfeet.security.AuthenticatedUser;
import com.bhc.bootfeet.service.AuditService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
import static org.springframework.http.HttpStatus.*;

@RestController
@RequestMapping("/api/admin")
@Transactional(readOnly=true)
public class AdminDirectoryController {
    private final StudentRepository students;
    private final StudentEventRepository links;
    private final AttemptRepository attempts;
    private final ResultRepository results;
    private final UserManagementService userManagement;
    private final AuditService audit;

    public AdminDirectoryController(StudentRepository students,
            StudentEventRepository links, AttemptRepository attempts, ResultRepository results, AuditService audit, UserManagementService userManagement) {
        this.userManagement = userManagement;
        this.students = students;
        this.links = links;
        this.attempts = attempts;
        this.results = results;
        this.audit = audit;
    }

    public record Participation(String event, String teamCode, RegistrationStatus status, boolean checkedIn) {}
    public record StudentView(Long id, Long userId, ParticipantUpdateRequest profile, List<String> registrations, List<String> history, List<Participation> participation) {}

    @GetMapping("/students")
    public List<StudentView> directory() {
        Map<Long,List<String>> events = new HashMap<>();
        Map<Long,List<Participation>> participation = new HashMap<>();
        for (StudentEvent link : links.findAll()) {
            participation.computeIfAbsent(link.getStudent().getId(), k -> new ArrayList<>()).add(
                    new Participation(link.getEvent().getTitle(), link.getTeam()==null ? null : link.getTeam().getTeamCode(),
                            link.getStatus(), link.isCheckedIn()));
            events.computeIfAbsent(link.getStudent().getId(), k -> new ArrayList<>()).add(
                link.getEvent().getTitle() + " · " + link.getStatus() +
                (link.getTeam() == null ? "" : " · " + link.getTeam().getTeamName() + " (" + link.getTeam().getTeamCode() + ")"));
        }
        Map<Long,String> scores = new HashMap<>();
        results.findAll().forEach(r -> scores.put(r.getAttempt().getId(), r.isPassed() == null ? "grading pending" : r.getScore()+"/"+r.getTotalMarks()));
        Map<Long,List<String>> history = new HashMap<>();
        for (Attempt a : attempts.findAll()) {
            history.computeIfAbsent(a.getStudent().getId(), k -> new ArrayList<>()).add(
                a.getTest().getTitle() + " · " + a.getStatus() + (a.getReviewStatus()==null ? "" : " ("+a.getReviewStatus()+")") + " · " + scores.getOrDefault(a.getId(),"unscored"));
        }
        return students.findAll().stream().filter(s -> !s.isArchived()).map(s -> new StudentView(s.getId(), s.getUser()==null ? null : s.getUser().getId(),
            new ParticipantUpdateRequest(s.getName(),s.getRegisterNo(),s.getCollege(),s.getDepartment(),s.getYear(),s.getEmail(),s.getPhone()),
            events.getOrDefault(s.getId(),List.of()), history.getOrDefault(s.getId(),List.of()),
            participation.getOrDefault(s.getId(),List.of()))).toList();
    }

    @DeleteMapping("/students/{id}")
    @Transactional
    public void archive(@AuthenticationPrincipal AuthenticatedUser actor,@PathVariable Long id) {
        Student st = students.findAllByIdInOrderByIdAscForUpdate(List.of(id)).stream().findFirst()
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND));
        if (links.findByStudentIdOrderByCreatedAtDesc(id).stream().anyMatch(link -> link.getStatus().consumesSlot()))
            throw new ResponseStatusException(CONFLICT,"Cancel active registrations first");
        st.setArchived(true);
        if (st.getUser()!=null) {
            st.getUser().setActive(false);
            st.getUser().setTokenVersion(st.getUser().getTokenVersion()+1);
        }
        audit.log(actor.userId(),actor.role(),"STUDENT_DELETED","STUDENT",id.toString(),"Profile archived");
    }

    @PutMapping("/students/{id}")
    @Transactional
    @ResponseStatus(NO_CONTENT)
    public void update(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser actor, @Valid @RequestBody ParticipantUpdateRequest p) {
        if (p.registerNo()==null) throw new ResponseStatusException(BAD_REQUEST,"Register number required");
        userManagement.updateStudent(id,p);
        audit.log(actor.userId(),"ADMIN","STUDENT_UPDATED","STUDENT",id.toString(),"Updated profile and linked account");
    }
}
