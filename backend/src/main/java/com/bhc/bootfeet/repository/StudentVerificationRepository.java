package com.bhc.bootfeet.repository;

import com.bhc.bootfeet.entity.StudentVerification;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface StudentVerificationRepository extends JpaRepository<StudentVerification, Long> {
    Optional<StudentVerification> findByRegistrationIdAndEventId(Long registrationId, Long eventId);
    List<StudentVerification> findByEventIdInOrderByCreatedAtDesc(List<Long> eventIds);
    List<StudentVerification> findByEventIdOrderByCreatedAtDesc(Long eventId);
    List<StudentVerification> findByStudentIdAndAdminStatus(Long studentId, String adminStatus);
    boolean existsByStudentIdAndEventIdAndAdminStatus(Long studentId, Long eventId, String adminStatus);
    long countByEventIdAndAdminStatus(Long eventId, String adminStatus);
    List<StudentVerification> findByEventIdAndAdminStatus(Long eventId, String adminStatus);
    long countByAdminStatus(String adminStatus);
    long countByTeamLeadStatus(String teamLeadStatus);
}
