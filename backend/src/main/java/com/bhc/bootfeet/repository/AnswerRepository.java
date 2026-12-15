package com.bhc.bootfeet.repository;

import com.bhc.bootfeet.entity.Answer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AnswerRepository extends JpaRepository<Answer, Long> {
    Optional<Answer> findByAttemptIdAndQuestionId(Long attemptId, Long questionId);
    List<Answer> findByAttemptId(Long attemptId);
}
