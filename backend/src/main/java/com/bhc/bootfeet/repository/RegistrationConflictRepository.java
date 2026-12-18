package com.bhc.bootfeet.repository;

import com.bhc.bootfeet.entity.ConflictStatus;
import com.bhc.bootfeet.entity.RegistrationConflict;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RegistrationConflictRepository extends JpaRepository<RegistrationConflict, Long> {

    @EntityGraph(attributePaths = {"event"})
    List<RegistrationConflict> findAllByOrderByCreatedAtDesc();

    @EntityGraph(attributePaths = {"event"})
    List<RegistrationConflict> findByEventIdOrderByCreatedAtDesc(Long eventId);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    java.util.Optional<RegistrationConflict> findLockedById(Long id);

    long countByStatus(ConflictStatus status);

    long countByEventIdAndStatus(Long eventId, ConflictStatus status);
}
