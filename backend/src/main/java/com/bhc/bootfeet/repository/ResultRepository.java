package com.bhc.bootfeet.repository;

import com.bhc.bootfeet.entity.Result;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ResultRepository extends JpaRepository<Result, Long> {
    Optional<Result> findByAttemptId(Long attemptId);

    @Query("SELECT r FROM Result r JOIN FETCH r.attempt JOIN FETCH r.test t JOIN FETCH t.event JOIN FETCH r.student WHERE r.student.id = :studentId ORDER BY r.createdAt DESC")
    List<Result> findByStudentIdOrderByCreatedAtDesc(@Param("studentId") Long studentId);

    @Query("SELECT r FROM Result r JOIN FETCH r.attempt JOIN FETCH r.test t JOIN FETCH t.event JOIN FETCH r.student WHERE r.test.id = :testId ORDER BY r.score DESC, r.createdAt ASC")
    List<Result> findByTestIdOrderByScoreDescCreatedAtAsc(@Param("testId") Long testId);

    @Query("SELECT r FROM Result r WHERE r.attempt.id IN :attemptIds")
    List<Result> findByAttemptIdIn(@Param("attemptIds") List<Long> attemptIds);
}
