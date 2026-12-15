package com.bhc.bootfeet.repository;

import com.bhc.bootfeet.entity.Student;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface StudentRepository extends JpaRepository<Student, Long> {
    Optional<Student> findByRegisterNoIgnoreCase(String registerNo);
    Optional<Student> findByUserId(Long userId);
}
