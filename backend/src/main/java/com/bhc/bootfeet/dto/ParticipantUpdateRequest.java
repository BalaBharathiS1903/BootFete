package com.bhc.bootfeet.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotBlank;

public record ParticipantUpdateRequest(
        @NotBlank @Size(max=120) String name,
        @Pattern(regexp="[A-Za-z0-9][A-Za-z0-9./_-]{0,39}") String registerNo,
        @Size(max=180) String college,
        @NotBlank @Size(max=100) String department,
        @NotBlank @Size(max=20) String year,
        @NotBlank @Email @Size(max=150) String email,
        @NotBlank @Pattern(regexp="[0-9+ -]{10,15}") String phone
) {}
