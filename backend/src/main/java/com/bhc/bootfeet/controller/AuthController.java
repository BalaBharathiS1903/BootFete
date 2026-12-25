package com.bhc.bootfeet.controller;


import com.bhc.bootfeet.dto.LoginRequest;
import com.bhc.bootfeet.dto.LoginResponse;
import com.bhc.bootfeet.security.AuthenticatedUser;
import com.bhc.bootfeet.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController

public class AuthController {

    @org.springframework.beans.factory.annotation.Value("${APP_AUTH_TRUST_NGINX:false}")
    private boolean trustNginx;

    private final AuthService authService;

    private final com.bhc.bootfeet.service.OtpRateLimit limit;

    public AuthController(AuthService authService, com.bhc.bootfeet.service.OtpRateLimit limit) {
        this.limit = limit;
        this.authService = authService;
    }

    @PostMapping("/api/auth/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request, null);
    }

    @PostMapping("/api/auth/logout")
    public Map<String, Object> logout(@AuthenticationPrincipal AuthenticatedUser principal) {
        return authService.logout(principal);
    }

    public record OtpRequest(@jakarta.validation.constraints.NotBlank
                             @jakarta.validation.constraints.Size(max=150) String username) {}

    public record EmailRequest(@jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Email
                               @jakarta.validation.constraints.Size(max=150) String email) {}

    public record VerifyRequest(@jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Email
                                @jakarta.validation.constraints.Size(max=150) String email,
                                @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Pattern(regexp="[0-9]{6}") String otp) {
        @Override public String toString() { return "VerifyRequest[redacted]"; }
    }

    @PostMapping({"/api/auth/send-otp", "/auth/send-otp"})
    public Map<String,String> sendEmail(@Valid @RequestBody EmailRequest request, jakarta.servlet.http.HttpServletRequest http) {
        return send(new OtpRequest(request.email()), http);
    }

    @PostMapping({"/api/auth/verify-otp", "/auth/verify-otp"})
    public LoginResponse verify(@Valid @RequestBody VerifyRequest request) {
        return authService.login(new LoginRequest(request.email(), request.otp()), null);
    }

    @PostMapping("/api/auth/otp")
    public Map<String,String> send(@Valid @RequestBody OtpRequest request, jakarta.servlet.http.HttpServletRequest http) {
        String address = trustNginx ? http.getHeader("X-Real-IP") : null;
        limit.check(address == null || address.isBlank() ? http.getRemoteAddr() : address);
        authService.requestCode(request.username());
        return Map.of("message","If your account is eligible, check your registered email. Allow 30 seconds between requests.");
    }

    @GetMapping("/api/auth/me")
    public Map<String, Object> me(@AuthenticationPrincipal AuthenticatedUser principal) {
        return authService.getCurrentUser(principal);
    }
}
