package com.bhc.bootfeet.dto;

import com.bhc.bootfeet.entity.Event;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;

public record EventDto(
        Long id,
        @NotBlank(message = "Title is required") String title,
        String description,
        String categoryColor,
        @NotNull(message = "Event date is required") LocalDate eventDate,
        @NotBlank(message = "Event time is required") String eventTime,
        @NotBlank(message = "Venue is required") String venue,
        String mapLink,
        @NotNull @DecimalMin("0.00") BigDecimal fee,
        @NotBlank(message = "Coordinator name is required") String coordinatorName,
        @NotBlank(message = "Coordinator phone is required") String coordinatorPhone,
        boolean isOpen
) {
    public static EventDto fromEntity(Event e) {
        return new EventDto(
                e.getId(),
                e.getTitle(),
                e.getDescription(),
                e.getCategoryColor(),
                e.getEventDate(),
                e.getEventTime(),
                e.getVenue(),
                e.getMapLink(),
                e.getFee(),
                e.getCoordinatorName(),
                e.getCoordinatorPhone(),
                e.isOpen()
        );
    }
}
