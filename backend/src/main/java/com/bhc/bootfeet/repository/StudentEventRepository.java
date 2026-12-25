package com.bhc.bootfeet.repository;

import com.bhc.bootfeet.entity.RegistrationStatus;
import com.bhc.bootfeet.entity.StudentEvent;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface StudentEventRepository extends JpaRepository<StudentEvent, Long> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select se from StudentEvent se where se.student.id=:student and se.event.id=:event")
    Optional<StudentEvent> lockForExam(@Param("student") Long student, @Param("event") Long event);


    long countByCheckedInTrueAndStatus(RegistrationStatus status);

    Optional<StudentEvent> findByStudentIdAndEventId(Long studentId, Long eventId);

    @EntityGraph(attributePaths = {"student", "event", "team", "registration"})
    @Query("SELECT se FROM StudentEvent se WHERE se.student.id = :studentId AND se.status IN :statuses")
    List<StudentEvent> findActiveByStudentIdWithEventRounds(
            @Param("studentId") Long studentId,
            @Param("statuses") Collection<RegistrationStatus> statuses);

    @EntityGraph(attributePaths = {"student", "event", "team", "registration"})
    List<StudentEvent> findByStudentIdOrderByCreatedAtDesc(Long studentId);

    @EntityGraph(attributePaths = {"student", "team", "registration"})
    List<StudentEvent> findByEventIdOrderByCreatedAtDesc(Long eventId);

    @EntityGraph(attributePaths = {"student", "team", "registration"})
    List<StudentEvent> findByRegistrationId(Long registrationId);

    @EntityGraph(attributePaths={"student","student.user"})
    List<StudentEvent> findByRegistrationIdIn(Collection<Long> ids);

    @EntityGraph(attributePaths={"event","event.rounds","event.rounds.venue"})
    List<StudentEvent> findByStudentIdInAndStatusIn(Collection<Long> ids, Collection<RegistrationStatus> statuses);

    @EntityGraph(attributePaths = {"student"})
    List<StudentEvent> findByEventIdAndStatus(Long eventId, RegistrationStatus status);

    @EntityGraph(attributePaths = {"student"})
    List<StudentEvent> findByEventIdAndQualifiedTrue(Long eventId);

    @Query("SELECT DISTINCT se.registration.id FROM StudentEvent se WHERE se.qualified = true AND se.registration.id IN :ids")
    java.util.Set<Long> qualifiedRegistrations(@Param("ids") Collection<Long> ids);

    boolean existsByStudentUserIdAndEventIdAndStatusIn(Long userId, Long eventId, Collection<RegistrationStatus> statuses);

    long countByStudentIdAndStatusIn(Long studentId, Collection<RegistrationStatus> statuses);

    long countByEventIdAndStatus(Long eventId, RegistrationStatus status);

    @Query("select se.event.id,count(se) from StudentEvent se where se.qualified=true group by se.event.id")
    List<Object[]> qualifiedCounts();

    @Query("select se.event.id,count(se) from StudentEvent se where se.status='CONFIRMED' group by se.event.id")
    List<Object[]> confirmedCounts();

    long countByEventIdAndQualifiedTrue(Long eventId);

    boolean existsByStudentIdAndEventIdAndStatus(Long studentId, Long eventId, RegistrationStatus status);
}
