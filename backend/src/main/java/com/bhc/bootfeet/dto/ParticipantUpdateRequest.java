package com.bhc.bootfeet.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record ParticipantUpdateRequest(
        @NotBlank String name,
        String college,
        @NotBlank String department,
        @NotBlank String year,
        @NotBlank @Email String email,
        @NotBlank String phone
) {}
