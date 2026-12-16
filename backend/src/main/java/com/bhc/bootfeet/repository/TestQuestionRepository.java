package com.bhc.bootfeet.repository;

import com.bhc.bootfeet.entity.TestQuestion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface TestQuestionRepository extends JpaRepository<TestQuestion, Long> {
    @Query("SELECT DISTINCT tq FROM TestQuestion tq JOIN FETCH tq.question q LEFT JOIN FETCH q.options WHERE tq.test.id = :testId ORDER BY tq.questionOrder ASC")
    List<TestQuestion> findByTestIdOrderByQuestionOrderAsc(@Param("testId") Long testId);
    boolean existsByTestIdAndQuestionId(Long testId, Long questionId);
    long countByTestId(Long testId);

    @Query("SELECT tq.test.id, COUNT(tq) FROM TestQuestion tq WHERE tq.test.id IN :testIds GROUP BY tq.test.id")
    List<Object[]> countByTestIdIn(@Param("testIds") List<Long> testIds);
}
