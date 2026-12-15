package com.bhc.bootfeet.security;

public record AuthenticatedUser(Long userId, String username, String role) {}
