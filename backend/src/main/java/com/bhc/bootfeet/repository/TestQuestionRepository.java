package com.bhc.bootfeet.repository;

import com.bhc.bootfeet.entity.TestQuestion;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TestQuestionRepository extends JpaRepository<TestQuestion, Long> {

    @EntityGraph(attributePaths = {"question", "question.options"})
    List<TestQuestion> findByTestIdOrderByQuestionOrderAsc(Long testId);

    boolean existsByTestIdAndQuestionId(Long testId, Long questionId);

    long countByTestId(Long testId);
    @org.springframework.data.jpa.repository.Query("select q.test.id,count(q) from TestQuestion q group by q.test.id")
    List<Object[]> groupedCounts();
}
