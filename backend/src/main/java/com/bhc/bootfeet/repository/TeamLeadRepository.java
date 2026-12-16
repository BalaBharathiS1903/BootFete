package com.bhc.bootfeet.repository;

import com.bhc.bootfeet.entity.TeamLead;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface TeamLeadRepository extends JpaRepository<TeamLead, Long> {
    Optional<TeamLead> findByUserId(Long userId);

    @Override
    @Query("SELECT tl FROM TeamLead tl JOIN FETCH tl.user ORDER BY tl.id ASC")
    List<TeamLead> findAll();
}
