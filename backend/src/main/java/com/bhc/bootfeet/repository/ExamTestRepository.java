package com.bhc.bootfeet.repository;

import com.bhc.bootfeet.entity.ExamTest;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ExamTestRepository extends JpaRepository<ExamTest, Long> {

    @EntityGraph(attributePaths = {"event", "questionBank"})
    List<ExamTest> findByEventIdInOrderByCreatedAtDesc(List<Long> eventIds);

    @EntityGraph(attributePaths = {"event", "questionBank"})
    List<ExamTest> findAllByOrderByCreatedAtDesc();

    @EntityGraph(attributePaths = {"event", "questionBank"})
    Optional<ExamTest> findWithDetailsById(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM ExamTest t WHERE t.id = :id")
    Optional<ExamTest> findByIdForUpdate(@Param("id") Long id);

    long countByActiveTrue();
    long countByStatus(String status);
}
