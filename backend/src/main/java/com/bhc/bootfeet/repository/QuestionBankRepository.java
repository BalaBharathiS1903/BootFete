package com.bhc.bootfeet.repository;

import com.bhc.bootfeet.entity.QuestionBank;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface QuestionBankRepository extends JpaRepository<QuestionBank, Long> {

    @EntityGraph(attributePaths = {"event", "createdBy"})
    List<QuestionBank> findByEventIdInOrderByCreatedAtDesc(List<Long> eventIds);

    @EntityGraph(attributePaths = {"event", "createdBy"})
    List<QuestionBank> findByEventIdOrderByCreatedAtDesc(Long eventId);

    @EntityGraph(attributePaths = {"event", "createdBy"})
    List<QuestionBank> findByStatusOrderByCreatedAtDesc(String status);

    @EntityGraph(attributePaths = {"event", "createdBy"})
    List<QuestionBank> findAllByOrderByCreatedAtDesc();

    @EntityGraph(attributePaths = {"event", "createdBy"})
    Optional<QuestionBank> findWithDetailsById(Long id);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    Optional<QuestionBank> findLockedById(Long id);

    long countByStatus(String status);
}
