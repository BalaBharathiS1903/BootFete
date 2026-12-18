package com.bhc.bootfeet.service;

import com.bhc.bootfeet.dto.RegistrationDto;
import com.bhc.bootfeet.entity.Student;
import com.bhc.bootfeet.repository.StudentRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

@Component
public class StudentResolutionHelper {

    private final StudentRepository studentRepository;

    public StudentResolutionHelper(StudentRepository studentRepository) {
        this.studentRepository = studentRepository;
    }

    private Long resolveOrCreateStudentId(RegistrationDto.MemberInput input) {
        String regNo = input.registerNo().trim().toUpperCase();
        String email = input.email().trim().toLowerCase();

        Optional<Student> byReg = studentRepository.findByRegisterNoIgnoreCase(regNo);
        Optional<Student> byEmail = studentRepository.findByEmailIgnoreCase(email);

        if (byReg.isPresent() != byEmail.isPresent() || (byReg.isPresent() && !byReg.get().getId().equals(byEmail.get().getId()))) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Roll number and email must match the same student"
            );
        }

        if (byReg.isPresent()) {
            return byReg.get().getId();
        }
        if (byEmail.isPresent()) {
            return byEmail.get().getId();
        }

        Student student = new Student();
        student.setRegisterNo(regNo);
        student.setEmail(email);
        student.setName(input.name().trim());
        student.setCollege(input.college() != null && !input.college().isBlank()
                ? input.college().trim()
                : "Bishop Heber College");
        student.setDepartment(input.department().trim());
        student.setYear(input.year().trim());
        student.setPhone(input.phone().trim());
        return studentRepository.saveAndFlush(student).getId();
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public Long resolveSafely(RegistrationDto.MemberInput input) {
        try {
            return resolveOrCreateStudentId(input);
        } catch (DataIntegrityViolationException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Student identity changed concurrently. Retry registration.", ex);
        }
    }
}
