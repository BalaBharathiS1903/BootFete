package com.bhc.bootfeet.repository;

import com.bhc.bootfeet.entity.Question;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface QuestionRepository extends JpaRepository<Question, Long> {
    List<Question> findByQuestionBankIdOrderByIdAsc(Long questionBankId);
    boolean existsByQuestionBankIdAndQuestionHash(Long questionBankId, String questionHash);
    long countByQuestionBankId(Long questionBankId);
}
