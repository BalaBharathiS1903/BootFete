package com.bhc.bootfeet.repository;

import com.bhc.bootfeet.entity.Attempt;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AttemptRepository extends JpaRepository<Attempt, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM Attempt a WHERE a.id = :id")
    Optional<Attempt> findByIdForUpdate(@Param("id") Long id);

    @Query("SELECT a FROM Attempt a JOIN FETCH a.student WHERE a.test.id = :testId ORDER BY a.startedAt DESC")
    List<Attempt> findByTestIdOrderByStartedAtDesc(@Param("testId") Long testId);
    List<Attempt> findByTestIdAndStatusOrderByStartedAtDesc(Long testId, String status);
    List<Attempt> findByStudentIdAndTestIdOrderByStartedAtDesc(Long studentId, Long testId);
    Optional<Attempt> findFirstByStudentIdAndTestIdAndStatusOrderByStartedAtDesc(Long studentId, Long testId, String status);
    boolean existsByStudentIdAndTestId(Long studentId, Long testId);
    long countByTestIdAndStatus(Long testId, String status);
}
