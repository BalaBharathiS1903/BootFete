package com.bhc.bootfeet.service;

import com.bhc.bootfeet.config.CacheConfig;
import com.bhc.bootfeet.dto.EventDto;
import com.bhc.bootfeet.dto.VenueDto;
import com.bhc.bootfeet.entity.*;
import com.bhc.bootfeet.repository.*;
import com.bhc.bootfeet.security.AuthenticatedUser;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
public class EventScheduleService {

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");
    private static final List<RegistrationStatus> ACTIVE_STATUSES = List.of(
            RegistrationStatus.PENDING,

            RegistrationStatus.CONFIRMED
    );

    private final EventRepository eventRepository;
    private final RoundRepository roundRepository;
    private final VenueRepository venueRepository;
    private final UserRepository userRepository;
    private final RegistrationRepository registrationRepository;
    private final AuditService auditService;

    public EventScheduleService(
            EventRepository eventRepository,
            RoundRepository roundRepository,
            VenueRepository venueRepository,
            UserRepository userRepository,
            RegistrationRepository registrationRepository,
            AuditService auditService) {
        this.eventRepository = eventRepository;
        this.roundRepository = roundRepository;
        this.venueRepository = venueRepository;
        this.userRepository = userRepository;
        this.registrationRepository = registrationRepository;
        this.auditService = auditService;
    }

    @Cacheable(CacheConfig.CACHE_VENUES)
    @Transactional(readOnly = true)
    public List<VenueDto.VenueResponse> listVenues() {
        return venueRepository.findAllByOrderByNameAsc().stream()
                .map(VenueDto.VenueResponse::fromEntity)
                .toList();
    }

    @CacheEvict(value = {CacheConfig.CACHE_VENUES, CacheConfig.CACHE_PUBLIC_EVENTS, CacheConfig.CACHE_PUBLIC_SCHEDULE}, allEntries = true)
    @Transactional
    public VenueDto.VenueResponse createVenue(VenueDto.VenueRequest req) {
        if (venueRepository.findByNameIgnoreCase(req.name().trim()).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Venue already exists: " + req.name());
        }
        Venue v = new Venue();
        v.setName(req.name().trim());
        v.setBuilding(req.building() != null ? req.building().trim() : null);
        v.setCapacity(req.capacity() != null ? req.capacity() : 60);
        return VenueDto.VenueResponse.fromEntity(venueRepository.save(v));
    }

    @CacheEvict(value = {CacheConfig.CACHE_VENUES, CacheConfig.CACHE_PUBLIC_EVENTS, CacheConfig.CACHE_PUBLIC_SCHEDULE}, allEntries = true)
    @Transactional
    public VenueDto.VenueResponse updateVenue(Long id, VenueDto.VenueRequest req) {
        Venue v = venueRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Venue not found"));
        if (venueRepository.findByNameIgnoreCase(req.name().trim())
                .filter(existing -> !existing.getId().equals(id)).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Venue already exists: " + req.name());
        }
        v.setName(req.name().trim());
        v.setBuilding(req.building() != null ? req.building().trim() : null);
        if (req.capacity() != null) v.setCapacity(req.capacity());
        return VenueDto.VenueResponse.fromEntity(venueRepository.save(v));
    }

    @CacheEvict(value = {CacheConfig.CACHE_VENUES, CacheConfig.CACHE_PUBLIC_EVENTS, CacheConfig.CACHE_PUBLIC_SCHEDULE}, allEntries = true)
    @Transactional
    public void deleteVenue(Long id) {
        if (!venueRepository.existsById(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Venue not found");
        }
        if (roundRepository.existsByVenueId(id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot delete venue that is assigned to event rounds");
        }
        venueRepository.deleteById(id);
    }

    private Map<Long,Long> activeCounts() {
        Map<Long,Long> result = new java.util.HashMap<>();
        for (Object[] row : registrationRepository.countActiveRegistrationsPerEvent())
            result.put((Long)row[0],(Long)row[2]);
        return result;
    }

    @Cacheable(CacheConfig.CACHE_PUBLIC_EVENTS)
    @Transactional(readOnly = true)
    public List<EventDto.EventView> listPublicOpenEvents() {
        var counts = activeCounts();
        return eventRepository.findAllByOrderByIdAsc().stream()
                .filter(Event::isPublished)
                .sorted(java.util.Comparator.comparing(Event::getTitle))
                .map(ev -> EventDto.EventView.fromEntity(ev,
                        counts.getOrDefault(ev.getId(),0L)).forPublic())
                .toList();
    }

    @Transactional(readOnly = true)
    public List<EventDto.EventView> listAllEvents() {
        var counts = activeCounts();
        return eventRepository.findAllByOrderByIdAsc().stream()
                .map(ev -> EventDto.EventView.fromEntity(ev,
                        counts.getOrDefault(ev.getId(),0L)))
                .toList();
    }

    @Transactional(readOnly = true)
    public EventDto.EventView getEventView(Long id) {
        Event ev = eventRepository.findWithDetailsById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found"));
        long activeCount = registrationRepository.countByEventIdAndStatusIn(id, ACTIVE_STATUSES);
        return EventDto.EventView.fromEntity(ev, activeCount);
    }

    @Cacheable(CacheConfig.CACHE_PUBLIC_SCHEDULE)
    @Transactional(readOnly = true)
    public List<EventDto.ScheduleItemView> getPublicSchedule() {
        return roundRepository.findAllByOrderByRoundDateAscStartTimeAsc().stream()
                .filter(r -> r.getEvent().isPublished())
                .map(r -> new EventDto.ScheduleItemView(
                        r.getId(),
                        r.getEvent().getId(),
                        r.getEvent().getTitle(), r.getEvent().getPrice(),
                        r.getEvent().getEventType(),
                        r.getEvent().getMinTeamSize(),
                        r.getEvent().getMaxTeamSize(),
                        r.getEvent().getCategoryColor(),
                        r.getRoundType(),
                        r.getRoundDate(),
                        r.getStartTime(),
                        r.getEndTime(),
                        r.getVenue().getId(),
                        r.getVenue().getName(),
                        r.getVenue().getBuilding(),
                        r.getEvent().isOpen()
                ))
                .toList();
    }

    @Caching(evict = {
        @CacheEvict(value = CacheConfig.CACHE_PUBLIC_EVENTS, allEntries = true),
        @CacheEvict(value = CacheConfig.CACHE_PUBLIC_SCHEDULE, allEntries = true)
    })
    @Transactional
    public EventDto.EventSaveResult createEvent(AuthenticatedUser admin, EventDto.SaveEventRequest req) {
        Event event = new Event();
        applyEventAndRounds(event, req);
        applyPublication(event, req, admin);
        event = eventRepository.save(event);
        Event reloaded = eventRepository.findWithDetailsById(event.getId()).orElse(event);

        if (admin != null) {
            auditService.log(admin.userId(), "ADMIN", "EVENT_CREATED", "EVENT",
                    String.valueOf(reloaded.getId()), reloaded.getTitle());
        }

        List<EventDto.VenueConflictWarning> warnings = computeVenueConflictWarnings();
        return new EventDto.EventSaveResult(EventDto.EventView.fromEntity(reloaded, 0), warnings);
    }

    @Caching(evict = {
        @CacheEvict(value = CacheConfig.CACHE_PUBLIC_EVENTS, allEntries = true),
        @CacheEvict(value = CacheConfig.CACHE_PUBLIC_SCHEDULE, allEntries = true)
    })
    @Transactional
    public EventDto.EventSaveResult updateEvent(AuthenticatedUser admin, Long id, EventDto.SaveEventRequest req) {
        Event event = eventRepository.findLockedById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found"));
        CompetitionService.requireUnfinished(event);
        applyEventAndRounds(event, req);
        applyPublication(event, req, admin);
        event = eventRepository.save(event);
        Event reloaded = eventRepository.findWithDetailsById(event.getId()).orElse(event);

        if (admin != null) {
            auditService.log(admin.userId(), "ADMIN", "EVENT_UPDATED", "EVENT",
                    String.valueOf(reloaded.getId()), reloaded.getTitle());
        }

        long activeCount = registrationRepository.countByEventIdAndStatusIn(id, ACTIVE_STATUSES);
        List<EventDto.VenueConflictWarning> warnings = computeVenueConflictWarnings();
        return new EventDto.EventSaveResult(EventDto.EventView.fromEntity(reloaded, activeCount), warnings);
    }

    @Caching(evict = {
        @CacheEvict(value = CacheConfig.CACHE_PUBLIC_EVENTS, allEntries = true),
        @CacheEvict(value = CacheConfig.CACHE_PUBLIC_SCHEDULE, allEntries = true)
    })
    @Transactional
    public EventDto.EventView toggleEventOpen(AuthenticatedUser admin, Long id) {
        Event event = eventRepository.findLockedById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found"));
        CompetitionService.requireUnfinished(event);
        event.setOpen(!event.isOpen());
        event.recordEdit(admin.userId());
        auditService.log(admin.userId(),"ADMIN","EVENT_TOGGLED","EVENT",id.toString(),"open="+event.isOpen());
        event = eventRepository.save(event);
        long activeCount = registrationRepository.countByEventIdAndStatusIn(id, ACTIVE_STATUSES);
        return EventDto.EventView.fromEntity(event, activeCount);
    }

    @Caching(evict = {
        @CacheEvict(value = CacheConfig.CACHE_PUBLIC_EVENTS, allEntries = true),
        @CacheEvict(value = CacheConfig.CACHE_PUBLIC_SCHEDULE, allEntries = true)
    })
    @Transactional
    public void deleteEvent(AuthenticatedUser admin, Long id) {
        Event event = eventRepository.findLockedById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found"));
        CompetitionService.requireUnfinished(event);
        if (registrationRepository.existsByEventId(id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot delete event with registrations. Close registration instead.");
        }
        eventRepository.delete(event);
        if (admin != null) {
            auditService.log(admin.userId(), "ADMIN", "EVENT_DELETED", "EVENT", String.valueOf(id), event.getTitle());
        }
    }

    @Transactional(readOnly = true)
    public List<EventDto.VenueConflictWarning> computeVenueConflictWarnings() {
        List<Round> allRounds = roundRepository.findAllByOrderByRoundDateAscStartTimeAsc();
        List<EventDto.VenueConflictWarning> warnings = new ArrayList<>();

        for (int i = 0; i < allRounds.size(); i++) {
            Round r1 = allRounds.get(i);
            for (int j = i + 1; j < allRounds.size(); j++) {
                Round r2 = allRounds.get(j);
                if (r1.getVenue().getId().equals(r2.getVenue().getId()) && r1.overlapsTime(r2)) {
                    String t1 = r1.getStartTime().format(TIME_FMT) + "-" + r1.getEndTime().format(TIME_FMT);
                    String t2 = r2.getStartTime().format(TIME_FMT) + "-" + r2.getEndTime().format(TIME_FMT);
                    String msg = r1.getVenue().getName() + " is double-booked on " + r1.getRoundDate()
                            + ": " + r1.getEvent().getTitle() + " (" + r1.getRoundType() + " " + t1 + ")"
                            + " & " + r2.getEvent().getTitle() + " (" + r2.getRoundType() + " " + t2 + ")";
                    warnings.add(new EventDto.VenueConflictWarning(
                            r1.getVenue().getId(),
                            r1.getVenue().getName(),
                            r1.getRoundDate(),
                            r1.getEvent().getId(),
                            r1.getEvent().getTitle(),
                            r1.getRoundType(),
                            t1,
                            r2.getEvent().getId(),
                            r2.getEvent().getTitle(),
                            r2.getRoundType(),
                            t2,
                            msg
                    ));
                }
            }
        }
        return warnings;
    }

    private void applyPublication(Event event, EventDto.SaveEventRequest req, AuthenticatedUser admin) {
        if (req.published() != null) event.setPublished(req.published());
        if (req.information() != null) {
            String url = req.information().documentUrl();
            if (url != null && !url.isBlank() && !url.matches("https://docs[.]google[.]com/document/d/[a-zA-Z0-9_-]+(?:/[^\\s]*)?"))
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Use a Google Docs document URL");
            String original = event.getInformation() == null ? url : event.getInformation().originalUrl();
            event.setInformation(req.information().withOriginal(original));
        }
        if (admin != null) event.recordEdit(admin.userId());
    }

    private void applyEventAndRounds(Event event, EventDto.SaveEventRequest req) {
        event.setTitle(req.title().trim());
        event.setDescription(req.description());
        event.setCategoryColor(req.categoryColor() != null && !req.categoryColor().isBlank() ? req.categoryColor().trim() : "purple");
        if (req.mapLink()!=null && !req.mapLink().isBlank() && !req.mapLink().matches("https?://[^\\s]+"))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Use an HTTP or HTTPS map link");
        event.setMapLink(req.mapLink());
        event.setEventType(req.eventType());

        int minSize = req.eventType() == EventType.INDIVIDUAL ? 1 : (req.minTeamSize() != null ? req.minTeamSize() : 2);
        int maxSize = req.eventType() == EventType.INDIVIDUAL ? 1 : (req.maxTeamSize() != null ? req.maxTeamSize() : Math.max(minSize, 2));
        if (maxSize < minSize) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "maxTeamSize cannot be smaller than minTeamSize");
        }
        event.setMinTeamSize(minSize);
        event.setMaxTeamSize(maxSize);
        if (req.isOpen() != null) {
            event.setOpen(req.isOpen());
        }

        if (req.eventHeadUserId() != null) {
            User lead = userRepository.findLockedById(req.eventHeadUserId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event Head user not found"));
            if (!lead.isActive() || lead.getRole().getName() != RoleName.EVENT_HEAD) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selected user does not have EVENT_HEAD role");
            }
            eventRepository.findByEventHeadId(lead.getId()).ifPresent(other -> {
                if (!other.getId().equals(event.getId())) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "Event Head is already assigned to " + other.getTitle());
                }
            });
            event.setEventHead(lead);
        } else if (req.information() != null) event.setEventHead(null);

        if (req.staffCoordinatorName()!=null)
            event.setStaffCoordinatorName(req.staffCoordinatorName().isBlank() ? "To be confirmed" : req.staffCoordinatorName().trim());
        if (req.price()!=null) event.setPrice(req.price());

        if (req.rounds() != null) {
            Set<RoundType> seenTypes = new HashSet<>();
            // Keep the managed rows for retained round types. Replacing them can insert
            // before orphan removal and violate the unique (event, round_type) key.
            Map<RoundType, Round> existing = new EnumMap<>(RoundType.class);
            event.getRounds().forEach(round -> existing.put(round.getRoundType(), round));
            for (EventDto.RoundRequest rr : req.rounds()) {
                if (!seenTypes.add(rr.roundType())) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Duplicate round type: " + rr.roundType());
                }
                if (!rr.endTime().isAfter(rr.startTime())) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, rr.roundType() + " end time must be after start time");
                }
                Venue venue = venueRepository.findById(rr.venueId())
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Venue not found: " + rr.venueId()));
                Round round = existing.get(rr.roundType());
                if (round == null) {
                    round = new Round();
                    event.getRounds().add(round);
                }
                round.setEvent(event);
                round.setRoundType(rr.roundType());
                round.setRoundDate(rr.roundDate());
                round.setStartTime(rr.startTime());
                round.setEndTime(rr.endTime());
                round.setVenue(venue);
            }
            if (event.getId() != null && existing.keySet().stream().anyMatch(type -> !seenTypes.contains(type))) {
                for (Registration entry : registrationRepository.findByEventIdOrderByCreatedAtDesc(event.getId())) {
                    if ((!seenTypes.contains(RoundType.PRELIMS) && entry.getPrelimsScore() != null)
                            || (!seenTypes.contains(RoundType.FINALS) && entry.getFinalsScore() != null)) {
                        throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot remove a scored round");
                    }
                }
            }
            event.getRounds().removeIf(round -> !seenTypes.contains(round.getRoundType()));
        }
    }
}
