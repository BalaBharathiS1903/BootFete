package com.bhc.bootfeet.dto;

import com.bhc.bootfeet.entity.Event;
import com.bhc.bootfeet.entity.EventInformation;
import com.bhc.bootfeet.entity.EventType;
import com.bhc.bootfeet.entity.Round;
import com.bhc.bootfeet.entity.RoundType;
import com.bhc.bootfeet.entity.User;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public class EventDto {

    public record RoundRequest(
            @NotNull(message = "Round type is required") RoundType roundType,
            @NotNull(message = "Round date is required") LocalDate roundDate,
            @NotNull(message = "Start time is required") LocalTime startTime,
            @NotNull(message = "End time is required") LocalTime endTime,
            @NotNull(message = "Venue is required") Long venueId
    ) {}

    public record RoundView(
            Long id,
            RoundType roundType,
            LocalDate roundDate,
            LocalTime startTime,
            LocalTime endTime,
            Long venueId,
            String venueName,
            String building
    ) {
        public static RoundView fromEntity(Round r) {
            return new RoundView(
                    r.getId(),
                    r.getRoundType(),
                    r.getRoundDate(),
                    r.getStartTime(),
                    r.getEndTime(),
                    r.getVenue().getId(),
                    r.getVenue().getName(),
                    r.getVenue().getBuilding()
            );
        }
    }

    public record UserRef(
            Long id,
            String username,
            String fullName,
            String email,
            String phone,
            String department
    ) {
        public static UserRef fromEntity(User u) {
            if (u == null) return null;
            return new UserRef(
                    u.getId(),
                    u.getUsername(),
                    u.getFullName() != null ? u.getFullName() : u.getUsername(),
                    u.getEmail(),
                    com.bhc.bootfeet.service.RegistrationViewMapper.phone(u.getPhone()),
                    u.getDepartment()
            );
        }
    }

    public record SaveEventRequest(
            @NotBlank(message = "Title is required") @jakarta.validation.constraints.Size(max=150) String title,
            @jakarta.validation.constraints.Size(max=15000) String description,
            @jakarta.validation.constraints.Size(max=20) String categoryColor,
            @jakarta.validation.constraints.Size(max=500) String mapLink,
            @NotNull(message = "Event type is required") EventType eventType,
            @Min(1) Integer minTeamSize,
            @Min(1) Integer maxTeamSize,
            Boolean isOpen,
            Long eventHeadUserId,
            @jakarta.validation.constraints.Size(max=200) String staffCoordinatorName,
            @Min(150) @jakarta.validation.constraints.Max(150) Integer price,
            @Valid EventInformation information,
            Boolean published,
            @Valid List<@NotNull RoundRequest> rounds
    ) {}

    public record EventView(
            Long id,
            String title,
            String nickname,
            String description,
            String categoryColor,
            String mapLink,
            EventType eventType,
            int minTeamSize,
            int maxTeamSize,
            boolean isOpen,
            UserRef eventHead,
            String staffCoordinatorName, int price, boolean headConfirmed,
            List<RoundView> rounds,
            long activeRegistrationCount,
            EventInformation information, boolean published, Long editedBy, java.time.LocalDateTime editedAt,
            java.time.LocalDateTime completedAt
    ) {
        public EventView forPublic() {
            EventInformation info = information == null ? null : information.forPublic();
            return new EventView(id,title,nickname,description,categoryColor,mapLink,eventType,minTeamSize,maxTeamSize,isOpen,
                    publicContact(eventHead),
                    staffCoordinatorName, price, headConfirmed,
                    rounds,activeRegistrationCount,info,published,null,null,completedAt);
        }

        private static UserRef publicContact(UserRef assigned) {
            if (assigned == null) return null;
            return new UserRef(null, null, assigned.fullName(), null, null, null);
        }

        public static EventView fromEntity(Event e, long activeCount) {
            List<RoundView> roundViews = e.getRounds() == null ? List.of() : e.getRounds().stream()
                    .map(RoundView::fromEntity)
                    .toList();
            return new EventView(
                    e.getId(),
                    e.getTitle(),
                    e.getNickname(),
                    e.getDescription(),
                    e.getCategoryColor(),
                    e.getMapLink(),
                    e.getEventType(),
                    e.getMinTeamSize(),
                    e.getMaxTeamSize(),
                    e.isOpen(),
                    e.getEventHead() != null && e.getEventHead().isActive() ? UserRef.fromEntity(e.getEventHead()) : null,
                    e.getStaffCoordinatorName(), e.getPrice(), e.getEventHead()!=null && e.getEventHead().isActive(),
                    roundViews,
                    activeCount,
                    e.getInformation(), e.isPublished(), e.getEditedBy(), e.getEditedAt(),
                    e.getCompletedAt()
            );
        }
    }

    public record VenueConflictWarning(
            Long venueId,
            String venueName,
            LocalDate roundDate,
            Long firstEventId,
            String firstEventTitle,
            RoundType firstRoundType,
            String firstTimeRange,
            Long secondEventId,
            String secondEventTitle,
            RoundType secondRoundType,
            String secondTimeRange,
            String message
    ) {}

    public record ScheduleItemView(
            Long roundId,
            Long eventId,
            String eventTitle, int price,
            EventType eventType,
            int minTeamSize,
            int maxTeamSize,
            String categoryColor,
            RoundType roundType,
            LocalDate roundDate,
            LocalTime startTime,
            LocalTime endTime,
            Long venueId,
            String venueName,
            String building,
            boolean isOpen
    ) {}

    public record EventSaveResult(
            EventView event,
            List<VenueConflictWarning> venueWarnings
    ) {}
}
