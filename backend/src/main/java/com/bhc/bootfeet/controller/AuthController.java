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

    public record OtpRequest(@jakarta.validation.constraints.NotBlank
                             @jakarta.validation.constraints.Size(max=150) String username) {}

    @PostMapping("/otp")
    public Map<String,String> send(@Valid @RequestBody OtpRequest request) {
        authService.requestCode(request.username());
        return Map.of("message","If your account is eligible, check your registered email. Allow 60 seconds between requests.");
    }

    @GetMapping("/me")
    public Map<String, Object> me(@AuthenticationPrincipal AuthenticatedUser principal) {
        return authService.getCurrentUser(principal);
    }
}
