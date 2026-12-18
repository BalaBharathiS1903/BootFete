package com.bhc.bootfeet.repository;

import com.bhc.bootfeet.entity.Question;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface QuestionRepository extends JpaRepository<Question, Long> {

    @EntityGraph(attributePaths = {"options"})
    List<Question> findByQuestionBankIdOrderByIdAsc(Long questionBankId);

    boolean existsByQuestionBankIdAndQuestionHash(Long questionBankId, String questionHash);
    long countByQuestionBankId(Long questionBankId);
    @org.springframework.data.jpa.repository.Query("select q.questionBank.id,count(q) from Question q group by q.questionBank.id")
    List<Object[]> groupedCounts();
}
