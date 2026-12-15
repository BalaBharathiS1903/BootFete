package com.bhc.bootfeet.dto;

public record LoginResponse(
        String token,
        String username,
        String role,
        Long userId,
        boolean mustChangePassword
) {}
