package com.bhc.bootfeet.controller;

import com.bhc.bootfeet.dto.LoginRequest;
import com.bhc.bootfeet.dto.LoginResponse;
import com.bhc.bootfeet.entity.RoleName;
import com.bhc.bootfeet.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/auth")
public class AdminAuthController {

    private final AuthService authService;

    public AdminAuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request, RoleName.ADMIN);
    }
}
