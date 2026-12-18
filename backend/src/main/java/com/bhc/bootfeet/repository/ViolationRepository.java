package com.bhc.bootfeet.repository;

import com.bhc.bootfeet.entity.Violation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ViolationRepository extends JpaRepository<Violation, Long> {
    List<Violation> findTop5ByAttemptIdOrderByCreatedAtDesc(Long attemptId);
    List<Violation> findByAttemptIdInOrderByCreatedAtAsc(List<Long> ids);
    long countByAttemptId(Long attemptId);
}
