package com.bhc.bootfeet.controller;

import com.bhc.bootfeet.dto.ChangePasswordRequest;
import com.bhc.bootfeet.dto.LoginRequest;
import com.bhc.bootfeet.dto.LoginResponse;
import com.bhc.bootfeet.security.AuthenticatedUser;
import com.bhc.bootfeet.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request, null);
    }

    @PostMapping("/logout")
    public Map<String, Object> logout(@AuthenticationPrincipal AuthenticatedUser principal) {
        return authService.logout(principal);
    }

    @PostMapping("/request-otp")
    public Map<String, Object> requestOtp(@RequestBody Map<String, String> body) {
        return authService.requestOtp(body.get("username"));
    }

    @PostMapping("/change-password")
    public Map<String, Object> changePassword(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody ChangePasswordRequest request) {
        return authService.changePassword(principal, request);
    }

    @GetMapping("/me")
    public Map<String, Object> me(@AuthenticationPrincipal AuthenticatedUser principal) {
        return authService.getCurrentUser(principal);
    }
}
