package com.bhc.bootfeet.repository;

import com.bhc.bootfeet.entity.Attempt;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AttemptRepository extends JpaRepository<Attempt, Long> {

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    Optional<Attempt> findLockedById(Long id);

    @EntityGraph(attributePaths = {"student", "test", "test.event"})
    List<Attempt> findByTestIdOrderByStartedAtDesc(Long testId);

    @EntityGraph(attributePaths = {"student", "test", "test.event"})
    Optional<Attempt> findWithDetailsById(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM Attempt a WHERE a.student.id = :studentId AND a.test.id = :testId ORDER BY a.startedAt DESC")
    List<Attempt> findByStudentIdAndTestIdForUpdate(@Param("studentId") Long studentId, @Param("testId") Long testId);

    Optional<Attempt> findFirstByStudentIdAndTestIdAndStatusOrderByStartedAtDesc(Long studentId, Long testId, String status);
    @EntityGraph(attributePaths={"student","test","test.event"})
    List<Attempt> findByStatusOrderByIdDesc(String status, org.springframework.data.domain.Pageable page);

    @EntityGraph(attributePaths={"student","test","test.event"})
    List<Attempt> findByTestEventIdAndStatusOrderByIdDesc(Long eventId, String status, org.springframework.data.domain.Pageable page);

    boolean existsByStudentIdAndTestId(Long studentId, Long testId);
    @Query("select count(a)>0 from Attempt a where a.student.id=:student and a.test.event.id=:event " +
           "and a.test.testMode='LIVE' and a.test.status in ('LIVE','PAUSED') and a.status='IN_PROGRESS'")
    boolean hasActiveLiveAttempt(@Param("student") Long student, @Param("event") Long event);

    @Query("select count(a)>0 from Attempt a where a.student.id=:student and a.test.event.id=:event " +
           "and a.test.testMode='LIVE' and a.reviewStatus in ('PENDING','CONFIRMED','SEAT_EXPIRED')")
    boolean hasUnresolvedReview(@Param("student") Long student, @Param("event") Long event);

    @Query("select a.test.id,count(a) from Attempt a where a.status='IN_PROGRESS' group by a.test.id")
    List<Object[]> attendingCounts();

    long countByTestIdAndStatus(Long testId, String status);
}
