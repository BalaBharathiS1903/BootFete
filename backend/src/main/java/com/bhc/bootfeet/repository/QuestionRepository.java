package com.bhc.bootfeet.repository;

import com.bhc.bootfeet.entity.Question;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface QuestionRepository extends JpaRepository<Question, Long> {
    @Query("SELECT DISTINCT q FROM Question q LEFT JOIN FETCH q.options WHERE q.questionBank.id = :questionBankId ORDER BY q.id ASC")
    List<Question> findByQuestionBankIdOrderByIdAsc(@Param("questionBankId") Long questionBankId);
    boolean existsByQuestionBankIdAndQuestionHash(Long questionBankId, String questionHash);
    long countByQuestionBankId(Long questionBankId);

    @Query("SELECT q.questionBank.id, COUNT(q) FROM Question q WHERE q.questionBank.id IN :bankIds GROUP BY q.questionBank.id")
    List<Object[]> countByQuestionBankIdIn(@Param("bankIds") List<Long> bankIds);
}
