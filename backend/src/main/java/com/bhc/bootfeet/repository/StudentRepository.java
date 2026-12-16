package com.bhc.bootfeet.repository;

import com.bhc.bootfeet.entity.Student;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface StudentRepository extends JpaRepository<Student, Long> {
    Optional<Student> findByRegisterNoIgnoreCase(String registerNo);
    Optional<Student> findByUserId(Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM Student s WHERE s.id = :id")
    Optional<Student> findByIdForUpdate(@Param("id") Long id);

    @Query("SELECT DISTINCT s.email FROM Student s WHERE s.email IS NOT NULL")
    List<String> findAllStudentEmails();

    @Query("SELECT DISTINCT r.student.email FROM Registration r WHERE r.paymentStatus IN ('PAID', 'FREE') AND r.student.email IS NOT NULL")
    List<String> findPaidOrFreeStudentEmails();

    @Query("SELECT DISTINCT sv.student.email FROM StudentVerification sv WHERE UPPER(sv.adminStatus) = 'APPROVED' AND sv.student.email IS NOT NULL")
    List<String> findApprovedStudentEmails();
}
