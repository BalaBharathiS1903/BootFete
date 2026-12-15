package com.bhc.bootfeet.repository;

import com.bhc.bootfeet.entity.Attempt;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AttemptRepository extends JpaRepository<Attempt, Long> {
    List<Attempt> findByTestIdOrderByStartedAtDesc(Long testId);
    List<Attempt> findByStudentIdAndTestIdOrderByStartedAtDesc(Long studentId, Long testId);
    Optional<Attempt> findFirstByStudentIdAndTestIdAndStatusOrderByStartedAtDesc(Long studentId, Long testId, String status);
    boolean existsByStudentIdAndTestId(Long studentId, Long testId);
    long countByTestIdAndStatus(Long testId, String status);
}
