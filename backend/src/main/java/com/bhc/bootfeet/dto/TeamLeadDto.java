package com.bhc.bootfeet.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import java.util.List;

public class TeamLeadDto {

    public record CreateRequest(
            @NotBlank String name,
            @NotBlank String username,
            @NotBlank @Email String email,
            String staffCode,
            String department,
            String phone,
            String password,
            List<Long> eventIds
    ) {}

    public record UpdateRequest(
            @NotBlank String name,
            String staffCode,
            String department,
            String phone,
            Boolean active,
            List<Long> eventIds
    ) {}

    public record EventRef(Long id, String title) {}

    public record Response(
            Long id,
            Long userId,
            String name,
            String username,
            String email,
            String staffCode,
            String department,
            String phone,
            boolean active,
            List<EventRef> assignedEvents
    ) {}
}
