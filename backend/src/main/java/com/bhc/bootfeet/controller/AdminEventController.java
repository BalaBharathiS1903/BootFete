package com.bhc.bootfeet.controller;

import com.bhc.bootfeet.dto.EventDto;
import com.bhc.bootfeet.dto.VenueDto;
import com.bhc.bootfeet.security.AuthenticatedUser;
import com.bhc.bootfeet.service.EventScheduleService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
public class AdminEventController {

    private final EventScheduleService eventScheduleService;

    public AdminEventController(EventScheduleService eventScheduleService) {
        this.eventScheduleService = eventScheduleService;
    }

    @GetMapping("/events")
    public List<EventDto.EventView> getAllEvents() {
        return eventScheduleService.listAllEvents();
    }

    @PostMapping("/events")
    @ResponseStatus(HttpStatus.CREATED)
    public EventDto.EventSaveResult createEvent(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @Valid @RequestBody EventDto.SaveEventRequest req) {
        return eventScheduleService.createEvent(admin, req);
    }

    @PutMapping("/events/{id}")
    public EventDto.EventSaveResult updateEvent(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable Long id,
            @Valid @RequestBody EventDto.SaveEventRequest req) {
        return eventScheduleService.updateEvent(admin, id, req);
    }

    @PatchMapping("/events/{id}/toggle")
    public EventDto.EventView toggleEventStatus(@AuthenticationPrincipal AuthenticatedUser admin, @PathVariable Long id) {
        return eventScheduleService.toggleEventOpen(admin,id);
    }

    @DeleteMapping("/events/{id}")
    public Map<String, String> deleteEvent(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable Long id) {
        eventScheduleService.deleteEvent(admin, id);
        return Map.of("message", "Event deleted");
    }

    @GetMapping("/events/venue-warnings")
    public List<EventDto.VenueConflictWarning> getVenueWarnings() {
        return eventScheduleService.computeVenueConflictWarnings();
    }

    @GetMapping("/venues")
    public List<VenueDto.VenueResponse> listVenues() {
        return eventScheduleService.listVenues();
    }

    @PostMapping("/venues")
    @ResponseStatus(HttpStatus.CREATED)
    public VenueDto.VenueResponse createVenue(@Valid @RequestBody VenueDto.VenueRequest req) {
        return eventScheduleService.createVenue(req);
    }

    @org.springframework.beans.factory.annotation.Autowired private com.bhc.bootfeet.service.AuditService audit;

    @org.springframework.transaction.annotation.Transactional
    @PutMapping("/venues/{id}")
    public VenueDto.VenueResponse updateVenue(@AuthenticationPrincipal AuthenticatedUser actor,@PathVariable Long id, @Valid @RequestBody VenueDto.VenueRequest req) {
        audit.log(actor.userId(),actor.role(),"VENUE_EDITED","VENUE",id.toString(),req.name());
        return eventScheduleService.updateVenue(id, req);
    }

    @org.springframework.transaction.annotation.Transactional
    @DeleteMapping("/venues/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteVenue(@AuthenticationPrincipal AuthenticatedUser actor,@PathVariable Long id) {
        eventScheduleService.deleteVenue(id);
        audit.log(actor.userId(),actor.role(),"VENUE_DELETED","VENUE",id.toString(),"Removed unused venue");
    }
}
