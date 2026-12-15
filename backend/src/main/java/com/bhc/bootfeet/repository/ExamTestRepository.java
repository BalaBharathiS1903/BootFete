package com.bhc.bootfeet.repository;

import com.bhc.bootfeet.entity.ExamTest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ExamTestRepository extends JpaRepository<ExamTest, Long> {
    List<ExamTest> findByEventIdInAndActiveTrueOrderByCreatedAtDesc(List<Long> eventIds);
    List<ExamTest> findByEventIdInOrderByCreatedAtDesc(List<Long> eventIds);
    List<ExamTest> findAllByOrderByCreatedAtDesc();
    long countByActiveTrue();
    long countByStatus(String status);
}
