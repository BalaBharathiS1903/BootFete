package com.bhc.bootfeet.repository;

import com.bhc.bootfeet.entity.QuestionApprovalHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface QuestionApprovalHistoryRepository extends JpaRepository<QuestionApprovalHistory, Long> {
    List<QuestionApprovalHistory> findByQuestionBankIdOrderByCreatedAtDesc(Long questionBankId);
}
