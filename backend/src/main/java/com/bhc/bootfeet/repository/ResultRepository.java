package com.bhc.bootfeet.repository;

import com.bhc.bootfeet.entity.Result;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ResultRepository extends JpaRepository<Result, Long> {

    boolean existsByTestIdAndPassedIsNull(Long testId);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    Optional<Result> findLockedById(Long id);

    @EntityGraph(attributePaths = {"attempt", "test", "test.event", "student"})
    Optional<Result> findByAttemptId(Long attemptId);

    @EntityGraph(attributePaths = {"attempt", "test", "test.event", "student"})
    List<Result> findByStudentIdOrderByCreatedAtDesc(Long studentId);

    @EntityGraph(attributePaths = {"attempt", "test", "test.event", "student"})
    List<Result> findByTestIdOrderByScoreDescCreatedAtAsc(Long testId);
}
