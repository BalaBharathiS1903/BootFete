package com.bhc.bootfeet.repository;

import com.bhc.bootfeet.entity.AttemptDecision;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;

public interface AttemptDecisionRepository extends JpaRepository<AttemptDecision, Long> {
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths={"attempt","destination","replacement"})
    List<AttemptDecision> findByAttemptIdInOrderByIdDesc(List<Long> ids);
    List<AttemptDecision> findByAttemptIdOrderByIdDesc(Long id);
    Optional<AttemptDecision> findByReservationKey(String key);
    List<AttemptDecision> findByDestinationIdAndReservationKeyIsNotNull(Long id);
}
