package com.bhc.bootfeet.repository;

import com.bhc.bootfeet.entity.TeamLeadEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TeamLeadEventRepository extends JpaRepository<TeamLeadEvent, Long> {
    List<TeamLeadEvent> findByTeamLeadId(Long teamLeadId);
    List<TeamLeadEvent> findByTeamLeadUserId(Long userId);
    List<TeamLeadEvent> findByEventId(Long eventId);
    boolean existsByTeamLeadUserIdAndEventId(Long userId, Long eventId);
    void deleteByTeamLeadId(Long teamLeadId);
}
