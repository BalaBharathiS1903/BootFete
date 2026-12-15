package com.bhc.bootfeet.repository;

import com.bhc.bootfeet.entity.QuestionBank;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface QuestionBankRepository extends JpaRepository<QuestionBank, Long> {
    List<QuestionBank> findByEventIdInOrderByCreatedAtDesc(List<Long> eventIds);
    List<QuestionBank> findByEventIdOrderByCreatedAtDesc(Long eventId);
    List<QuestionBank> findByStatusOrderByCreatedAtDesc(String status);
    long countByStatus(String status);
}
