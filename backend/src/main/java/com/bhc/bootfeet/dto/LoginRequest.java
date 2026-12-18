package com.bhc.bootfeet.dto;

import jakarta.validation.constraints.*;

public record LoginRequest(@NotBlank @Size(max=150) String username,
                           @NotBlank @Pattern(regexp="[0-9]{6}") String otp) {
    @Override public String toString() { return "LoginRequest[redacted]"; }
}
