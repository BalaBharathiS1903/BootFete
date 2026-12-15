package com.bhc.bootfeet.repository;

import com.bhc.bootfeet.entity.QuestionUploadHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface QuestionUploadHistoryRepository extends JpaRepository<QuestionUploadHistory, Long> {
    List<QuestionUploadHistory> findByQuestionBankIdOrderByCreatedAtDesc(Long questionBankId);
}
