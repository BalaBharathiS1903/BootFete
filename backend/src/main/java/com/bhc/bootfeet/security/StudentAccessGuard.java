package com.bhc.bootfeet.security;

import com.bhc.bootfeet.entity.Student;
import com.bhc.bootfeet.repository.StudentRepository;
import com.bhc.bootfeet.repository.StudentVerificationRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Component
public class StudentAccessGuard {

    private final StudentRepository studentRepository;
    private final StudentVerificationRepository verificationRepository;

    public StudentAccessGuard(
            StudentRepository studentRepository,
            StudentVerificationRepository verificationRepository) {
        this.studentRepository = studentRepository;
        this.verificationRepository = verificationRepository;
    }

    public Student requireStudent(AuthenticatedUser principal) {
        if (principal == null || !"STUDENT".equals(principal.role())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Student access required");
        }
        return studentRepository.findByUserId(principal.userId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Student profile not linked"));
    }

    public List<Long> getApprovedEventIds(Student student) {
        return verificationRepository.findByStudentIdAndAdminStatus(student.getId(), "APPROVED").stream()
                .map(sv -> sv.getEvent().getId())
                .distinct()
                .toList();
    }

    public void assertEventApproved(Student student, Long eventId) {
        if (!verificationRepository.existsByStudentIdAndEventIdAndAdminStatus(student.getId(), eventId, "APPROVED")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You are not approved for this event");
        }
    }
}
