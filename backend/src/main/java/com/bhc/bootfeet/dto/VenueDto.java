package com.bhc.bootfeet.dto;

import com.bhc.bootfeet.entity.Venue;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public class VenueDto {

    public record VenueRequest(
            @NotBlank(message = "Venue name is required") String name,
            String building,
            @Min(1) Integer capacity
    ) {}

    public record VenueResponse(
            Long id,
            String name,
            String building,
            int capacity
    ) {
        public static VenueResponse fromEntity(Venue v) {
            return new VenueResponse(v.getId(), v.getName(), v.getBuilding(), v.getCapacity());
        }
    }
}
