package com.bhc.bootfeet.security;

import com.bhc.bootfeet.entity.Event;
import com.bhc.bootfeet.entity.RoleName;
import com.bhc.bootfeet.entity.User;
import com.bhc.bootfeet.repository.EventRepository;
import com.bhc.bootfeet.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class EventAccessGuard {

    private final EventRepository eventRepository;
    private final UserRepository userRepository;

    public EventAccessGuard(EventRepository eventRepository, UserRepository userRepository) {
        this.eventRepository = eventRepository;
        this.userRepository = userRepository;
    }

    public User requireActiveUser(AuthenticatedUser principal, RoleName expectedRole) {
        if (principal == null || !expectedRole.name().equals(principal.role())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, expectedRole.name() + " access required");
        }
        User user = userRepository.findWithRoleById(principal.userId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "User not found"));
        if (!user.isActive()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Account is deactivated");
        }
        return user;
    }

    public Event requireEventLeadAssignedEvent(AuthenticatedUser principal) {
        User user = requireActiveUser(principal, RoleName.EVENT_HEAD);
        return eventRepository.findByEventHeadId(user.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "No event assigned to this Event Head"));
    }

    public void assertEventLeadAccess(AuthenticatedUser principal, Long eventId) {
        Event assigned = requireEventLeadAssignedEvent(principal);
        if (eventId == null || !assigned.getId().equals(eventId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Event Head can only access their assigned event");
        }
    }

    public void assertCanAccessEvent(AuthenticatedUser principal, Long eventId) {
        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        if ("ADMIN".equals(principal.role())) return;
        if ("EVENT_HEAD".equals(principal.role())) {
            assertEventLeadAccess(principal, eventId);
            return;
        }
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied for this event");
    }
}
