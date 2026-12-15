package com.bhc.bootfeet.repository;

import com.bhc.bootfeet.entity.TeamLead;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface TeamLeadRepository extends JpaRepository<TeamLead, Long> {
    Optional<TeamLead> findByUserId(Long userId);
}
