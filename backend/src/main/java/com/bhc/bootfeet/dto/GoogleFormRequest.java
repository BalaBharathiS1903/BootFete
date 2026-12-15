package com.bhc.bootfeet.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record GoogleFormRequest(
        @NotBlank String name,
        @NotBlank String registerNo,
        String college,
        @NotBlank String department,
        @NotBlank String year,
        @NotBlank @Email String email,
        @NotBlank String phone,
        @NotEmpty List<String> eventTitles
) {}
