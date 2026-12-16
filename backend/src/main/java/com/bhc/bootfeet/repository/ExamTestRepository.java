package com.bhc.bootfeet.repository;

import com.bhc.bootfeet.entity.ExamTest;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ExamTestRepository extends JpaRepository<ExamTest, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM ExamTest t WHERE t.id = :id")
    Optional<ExamTest> findByIdForUpdate(@Param("id") Long id);

    List<ExamTest> findByEventIdInAndActiveTrueOrderByCreatedAtDesc(List<Long> eventIds);

    @Query("SELECT t FROM ExamTest t JOIN FETCH t.event JOIN FETCH t.questionBank WHERE t.event.id IN :eventIds ORDER BY t.createdAt DESC")
    List<ExamTest> findByEventIdInOrderByCreatedAtDesc(@Param("eventIds") List<Long> eventIds);

    @Query("SELECT t FROM ExamTest t JOIN FETCH t.event JOIN FETCH t.questionBank ORDER BY t.createdAt DESC")
    List<ExamTest> findAllByOrderByCreatedAtDesc();
    long countByActiveTrue();
    long countByStatus(String status);
}
