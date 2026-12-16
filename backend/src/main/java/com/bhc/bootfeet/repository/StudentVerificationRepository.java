package com.bhc.bootfeet.repository;

import com.bhc.bootfeet.entity.StudentVerification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface StudentVerificationRepository extends JpaRepository<StudentVerification, Long> {
    Optional<StudentVerification> findByRegistrationIdAndEventId(Long registrationId, Long eventId);

    @Query("""
            SELECT sv FROM StudentVerification sv
            JOIN FETCH sv.registration
            JOIN FETCH sv.event
            JOIN FETCH sv.student s
            LEFT JOIN FETCH s.user
            WHERE sv.event.id IN :eventIds
            ORDER BY sv.createdAt DESC
            """)
    List<StudentVerification> findByEventIdInOrderByCreatedAtDesc(@Param("eventIds") List<Long> eventIds);

    @Query("""
            SELECT sv FROM StudentVerification sv
            JOIN FETCH sv.registration
            JOIN FETCH sv.event
            JOIN FETCH sv.student s
            LEFT JOIN FETCH s.user
            WHERE sv.event.id = :eventId
            ORDER BY sv.createdAt DESC
            """)
    List<StudentVerification> findByEventIdOrderByCreatedAtDesc(@Param("eventId") Long eventId);

    @Query("""
            SELECT sv FROM StudentVerification sv
            JOIN FETCH sv.registration
            JOIN FETCH sv.event
            JOIN FETCH sv.student s
            LEFT JOIN FETCH s.user
            WHERE (:eventId IS NULL OR sv.event.id = :eventId)
              AND (:teamLeadStatus IS NULL OR UPPER(sv.teamLeadStatus) = UPPER(:teamLeadStatus))
              AND (:adminStatus IS NULL OR UPPER(sv.adminStatus) = UPPER(:adminStatus))
            ORDER BY sv.createdAt DESC
            """)
    List<StudentVerification> findFilteredForAdmin(
            @Param("eventId") Long eventId,
            @Param("teamLeadStatus") String teamLeadStatus,
            @Param("adminStatus") String adminStatus);

    @Query("SELECT sv FROM StudentVerification sv JOIN FETCH sv.event WHERE sv.student.id = :studentId AND sv.adminStatus = :adminStatus")
    List<StudentVerification> findByStudentIdAndAdminStatus(@Param("studentId") Long studentId, @Param("adminStatus") String adminStatus);

    boolean existsByStudentIdAndEventIdAndAdminStatus(Long studentId, Long eventId, String adminStatus);
    long countByEventIdAndAdminStatus(Long eventId, String adminStatus);

    @Query("SELECT sv FROM StudentVerification sv JOIN FETCH sv.student s LEFT JOIN FETCH s.user WHERE sv.event.id = :eventId AND sv.adminStatus = :adminStatus")
    List<StudentVerification> findByEventIdAndAdminStatus(@Param("eventId") Long eventId, @Param("adminStatus") String adminStatus);
    long countByAdminStatus(String adminStatus);
    long countByTeamLeadStatus(String teamLeadStatus);
}
