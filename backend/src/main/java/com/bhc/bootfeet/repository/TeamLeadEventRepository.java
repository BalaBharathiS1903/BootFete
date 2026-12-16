package com.bhc.bootfeet.repository;

import com.bhc.bootfeet.entity.TeamLeadEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface TeamLeadEventRepository extends JpaRepository<TeamLeadEvent, Long> {
    @Query("SELECT tle FROM TeamLeadEvent tle JOIN FETCH tle.event WHERE tle.teamLead.id = :teamLeadId")
    List<TeamLeadEvent> findByTeamLeadId(@Param("teamLeadId") Long teamLeadId);

    @Query("SELECT tle FROM TeamLeadEvent tle JOIN FETCH tle.event WHERE tle.teamLead.id IN :teamLeadIds")
    List<TeamLeadEvent> findByTeamLeadIdIn(@Param("teamLeadIds") List<Long> teamLeadIds);

    List<TeamLeadEvent> findByTeamLeadUserId(Long userId);
    List<TeamLeadEvent> findByEventId(Long eventId);
    boolean existsByTeamLeadUserIdAndEventId(Long userId, Long eventId);
    void deleteByTeamLeadId(Long teamLeadId);
}
