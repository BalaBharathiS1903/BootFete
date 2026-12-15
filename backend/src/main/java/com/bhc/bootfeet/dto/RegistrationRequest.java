package com.bhc.bootfeet.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;

import java.util.List;

public record RegistrationRequest(
        @NotBlank(message = "Name is required") String name,
        @NotBlank(message = "Register number is required") String registerNo,
        @NotBlank(message = "College name is required") String college,
        @NotBlank(message = "Department is required") String department,
        @NotBlank(message = "Year is required") String year,
        @NotBlank(message = "Email is required") @Email(message = "Invalid email address") String email,
        @NotBlank(message = "Phone number is required")
        @Pattern(regexp = "^[0-9+\\-\\s]{10,15}$", message = "Invalid phone number") String phone,
        @NotEmpty(message = "Select at least one event") List<Long> eventIds
) {}
