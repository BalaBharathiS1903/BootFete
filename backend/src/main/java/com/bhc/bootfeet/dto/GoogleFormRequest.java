package com.bhc.bootfeet.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import com.bhc.bootfeet.dto.RegistrationDto.MemberInput;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record GoogleFormRequest(
        @NotBlank @Size(max = 120) String name,
        @NotBlank @Size(max = 40) String registerNo,
        @Size(max = 180) String college,
        @NotBlank @Size(max = 100) String department,
        @NotBlank @Size(max = 20) String year,
        @NotBlank @Email @Size(max = 150) String email,
        @NotBlank @Size(max = 25) String phone,
        @NotEmpty List<@NotBlank @Size(max = 200) String> eventTitles,
        @Size(max = 150) String teamName,
        @Size(max = 40) String teamCode,
        @Valid List<@jakarta.validation.constraints.NotNull MemberInput> members
) {}
