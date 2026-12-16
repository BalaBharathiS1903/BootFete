package com.bhc.bootfeet.repository;

import com.bhc.bootfeet.entity.QuestionApprovalHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface QuestionApprovalHistoryRepository extends JpaRepository<QuestionApprovalHistory, Long> {
    @Query("SELECT h FROM QuestionApprovalHistory h JOIN FETCH h.actor WHERE h.questionBank.id = :questionBankId ORDER BY h.createdAt DESC")
    List<QuestionApprovalHistory> findByQuestionBankIdOrderByCreatedAtDesc(@Param("questionBankId") Long questionBankId);
}
