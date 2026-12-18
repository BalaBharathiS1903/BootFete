package com.bhc.bootfeet.controller;

import com.bhc.bootfeet.dto.EventDto;
import com.bhc.bootfeet.service.EventScheduleService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/public")
public class PublicEventController {

    private final EventScheduleService eventScheduleService;

    @Value("${app.event.lunch-break:12:30 PM - 01:30 PM}")
    private String lunchBreak;

    @Value("${app.event.date:20/01/2027}")
    private String festDate;

    public PublicEventController(EventScheduleService eventScheduleService) {
        this.eventScheduleService = eventScheduleService;
    }

    @GetMapping("/events")
    public List<EventDto.EventView> getOpenEvents() {
        return eventScheduleService.listPublicOpenEvents();
    }

    @GetMapping("/events/{id}")
    public EventDto.EventView getPublicEventDetails(@PathVariable Long id) {
        var view = eventScheduleService.getEventView(id);
        if (!view.published()) throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.NOT_FOUND,"Event not found");
        return view.forPublic();
    }

    @GetMapping("/schedule")
    public Map<String, Object> getSchedule() {
        return Map.of(
                "festDate", festDate,
                "lunchBreak", lunchBreak,
                "rounds", eventScheduleService.getPublicSchedule(),
                "venues", eventScheduleService.listVenues()
        );
    }
}
