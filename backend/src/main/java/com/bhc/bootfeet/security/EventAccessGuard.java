package com.bhc.bootfeet.security;

import com.bhc.bootfeet.entity.TeamLead;
import com.bhc.bootfeet.entity.TeamLeadEvent;
import com.bhc.bootfeet.repository.TeamLeadEventRepository;
import com.bhc.bootfeet.repository.TeamLeadRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Component
public class EventAccessGuard {

    private final TeamLeadRepository teamLeadRepository;
    private final TeamLeadEventRepository teamLeadEventRepository;

    public EventAccessGuard(TeamLeadRepository teamLeadRepository, TeamLeadEventRepository teamLeadEventRepository) {
        this.teamLeadRepository = teamLeadRepository;
        this.teamLeadEventRepository = teamLeadEventRepository;
    }

    public TeamLead requireTeamLead(AuthenticatedUser principal) {
        if (principal == null || !"TEAM_LEAD".equals(principal.role())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Team Lead access required");
        }
        TeamLead tl = teamLeadRepository.findByUserId(principal.userId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Team Lead profile not found"));
        if (!tl.isActive()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Team Lead account is deactivated");
        }
        return tl;
    }

    public List<Long> getAssignedEventIds(AuthenticatedUser principal) {
        TeamLead tl = requireTeamLead(principal);
        return teamLeadEventRepository.findByTeamLeadId(tl.getId()).stream()
                .map(tle -> tle.getEvent().getId())
                .toList();
    }

    public void assertEventAccess(AuthenticatedUser principal, Long eventId) {
        TeamLead tl = requireTeamLead(principal);
        if (eventId == null || !teamLeadEventRepository.existsByTeamLeadUserIdAndEventId(tl.getUser().getId(), eventId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You are not assigned to this event");
        }
    }

    public List<TeamLeadEvent> getAssignedEvents(AuthenticatedUser principal) {
        TeamLead tl = requireTeamLead(principal);
        return teamLeadEventRepository.findByTeamLeadId(tl.getId());
    }
}
