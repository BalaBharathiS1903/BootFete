package com.bhc.bootfeet.security;

import com.bhc.bootfeet.entity.RegistrationStatus;
import com.bhc.bootfeet.entity.Student;
import com.bhc.bootfeet.entity.StudentEvent;
import com.bhc.bootfeet.repository.StudentEventRepository;
import com.bhc.bootfeet.repository.StudentRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Component
public class StudentAccessGuard {

    private final StudentRepository studentRepository;
    private final StudentEventRepository studentEventRepository;

    public StudentAccessGuard(
            StudentRepository studentRepository,
            StudentEventRepository studentEventRepository) {
        this.studentRepository = studentRepository;
        this.studentEventRepository = studentEventRepository;
    }

    public Student requireStudent(AuthenticatedUser principal) {
        if (principal == null || !"STUDENT".equals(principal.role())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Student access required");
        }
        return studentRepository.findByUserId(principal.userId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Student profile not linked"));
    }

    public List<Long> getConfirmedEventIds(Student student) {
        return studentEventRepository
                .findActiveByStudentIdWithEventRounds(student.getId(), List.of(RegistrationStatus.CONFIRMED))
                .stream()
                .map(se -> se.getEvent().getId())
                .distinct()
                .toList();
    }

    public void assertEventConfirmed(Student student, Long eventId) {
        if (!studentEventRepository.existsByStudentIdAndEventIdAndStatus(
                student.getId(), eventId, RegistrationStatus.CONFIRMED)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You are not confirmed for this event");
        }
    }
}
