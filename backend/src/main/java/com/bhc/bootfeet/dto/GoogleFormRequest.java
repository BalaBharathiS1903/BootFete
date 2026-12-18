package com.bhc.bootfeet.dto;

import jakarta.validation.Valid;
import com.bhc.bootfeet.dto.RegistrationDto.MemberInput;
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
        @NotEmpty List<@NotBlank String> eventTitles,
        String teamName,
        String teamCode,
        @Valid List<@jakarta.validation.constraints.NotNull MemberInput> members
) {}
