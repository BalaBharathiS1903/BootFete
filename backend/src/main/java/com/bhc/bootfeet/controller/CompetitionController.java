package com.bhc.bootfeet.controller;

import com.bhc.bootfeet.security.AuthenticatedUser;
import com.bhc.bootfeet.service.CompetitionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
public class CompetitionController {
    private final CompetitionService service;
    public CompetitionController(CompetitionService service) { this.service = service; }

    @GetMapping({"/api/admin/events/{eventId}/standings", "/api/event-lead/events/{eventId}/standings",
            "/api/student/events/{eventId}/standings"})
    public CompetitionService.Overview standings(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long eventId) {
        return service.overview(user, eventId);
    }

    @PutMapping({"/api/admin/events/{eventId}/entries/{id}", "/api/event-lead/events/{eventId}/entries/{id}"})
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void record(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long eventId,
                       @PathVariable Long id, @Valid @RequestBody CompetitionService.Scores scores) {
        service.record(user, eventId, id, scores);
    }

    @PostMapping({"/api/admin/events/{eventId}/complete", "/api/event-lead/events/{eventId}/complete"})
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void complete(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long eventId) {
        service.complete(user, eventId);
    }
}
