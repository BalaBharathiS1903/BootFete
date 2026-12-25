package com.bhc.bootfeet.controller;

import com.bhc.bootfeet.dto.EventDto;
import com.bhc.bootfeet.service.EventScheduleService;
import com.bhc.bootfeet.config.FestivalProgram;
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
                "festDate", FestivalProgram.DAY.date().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")),
                "lunchBreak", FestivalProgram.DAY.lunchBreak(),
                "lunchStart", FestivalProgram.DAY.lunchStart(),
                "rounds", eventScheduleService.getPublicSchedule(),
                "venues", eventScheduleService.listVenues()
        );
    }
}
