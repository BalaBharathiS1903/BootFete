package com.bhc.bootfeet.repository;

import com.bhc.bootfeet.entity.TestQuestion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TestQuestionRepository extends JpaRepository<TestQuestion, Long> {
    List<TestQuestion> findByTestIdOrderByQuestionOrderAsc(Long testId);
}
