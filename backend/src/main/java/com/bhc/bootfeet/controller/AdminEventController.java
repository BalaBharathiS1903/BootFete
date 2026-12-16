package com.bhc.bootfeet.controller;

import com.bhc.bootfeet.dto.EventDto;
import com.bhc.bootfeet.entity.Event;
import com.bhc.bootfeet.repository.EventRepository;
import com.bhc.bootfeet.repository.RegistrationEventRepository;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/events")
@PreAuthorize("hasRole('ADMIN')")
public class AdminEventController {

    private final EventRepository eventRepository;
    private final RegistrationEventRepository registrationEventRepository;

    public AdminEventController(EventRepository eventRepository, RegistrationEventRepository registrationEventRepository) {
        this.eventRepository = eventRepository;
        this.registrationEventRepository = registrationEventRepository;
    }

    @GetMapping
    public List<EventDto> getAllEvents() {
        return eventRepository.findAll().stream()
                .map(EventDto::fromEntity)
                .toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EventDto createEvent(@Valid @RequestBody EventDto dto) {
        Event event = new Event();
        applyDto(event, dto);
        return EventDto.fromEntity(eventRepository.save(event));
    }

    @PutMapping("/{id}")
    public EventDto updateEvent(@PathVariable Long id, @Valid @RequestBody EventDto dto) {
        Event event = eventRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found"));
        applyDto(event, dto);
        return EventDto.fromEntity(eventRepository.save(event));
    }

    @PatchMapping("/{id}/toggle")
    public EventDto toggleEventStatus(@PathVariable Long id) {
        Event event = eventRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found"));
        event.setOpen(!event.isOpen());
        return EventDto.fromEntity(eventRepository.save(event));
    }

    @DeleteMapping("/{id}")
    public Map<String, String> deleteEvent(@PathVariable Long id) {
        Event event = eventRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found"));
        if (registrationEventRepository.existsByEventId(id)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Cannot delete event with existing registrations. Close it instead."
            );
        }
        eventRepository.delete(event);
        return Map.of("message", "Event deleted");
    }

    private void applyDto(Event event, EventDto dto) {
        String mapLink = dto.mapLink() != null ? dto.mapLink().trim() : null;
        if (mapLink != null && !mapLink.isEmpty()
                && !(mapLink.startsWith("https://") || mapLink.startsWith("http://"))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Map link must start with http:// or https://");
        }
        event.setTitle(dto.title().trim());
        event.setDescription(dto.description());
        event.setCategoryColor(dto.categoryColor() != null ? dto.categoryColor() : "purple");
        event.setEventDate(dto.eventDate());
        event.setEventTime(dto.eventTime());
        event.setVenue(dto.venue());
        event.setMapLink(mapLink);
        event.setFee(dto.fee());
        event.setCoordinatorName(dto.coordinatorName());
        event.setCoordinatorPhone(dto.coordinatorPhone());
        event.setOpen(dto.isOpen());
    }
}
