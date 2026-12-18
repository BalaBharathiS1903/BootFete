package com.bhc.bootfeet.controller;

import com.bhc.bootfeet.dto.UserManagementDto;
import com.bhc.bootfeet.entity.RoleName;
import com.bhc.bootfeet.security.AuthenticatedUser;
import com.bhc.bootfeet.service.UserManagementService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/users")
public class AdminUserController {

    private final UserManagementService userManagementService;

    public AdminUserController(UserManagementService userManagementService) {
        this.userManagementService = userManagementService;
    }

    @GetMapping("/history")
    public List<com.bhc.bootfeet.entity.AuditLog> history() {
        return userManagementService.history();
    }

    @GetMapping
    public List<UserManagementDto.UserView> listUsers(@RequestParam(required = false) RoleName role) {
        return userManagementService.listAllUsers(role);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> createUser(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @Valid @RequestBody UserManagementDto.CreateUserRequest req) {
        return userManagementService.createUser(admin, req);
    }

    @PutMapping("/{id}")
    public UserManagementDto.UserView updateUser(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable Long id,
            @Valid @RequestBody UserManagementDto.UpdateUserRequest req) {
        return userManagementService.updateUser(admin, id, req);
    }

    @PatchMapping("/{id}/toggle-active")
    public UserManagementDto.UserView toggleActive(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable Long id) {
        return userManagementService.toggleActive(admin, id);
    }

    @PutMapping("/events/{eventId}/assign-roles")
    public Map<String, String> assignEventRoles(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable Long eventId,
            @RequestBody UserManagementDto.AssignEventRolesRequest req) {
        userManagementService.assignEventRoles(admin, eventId, req);
        return Map.of("message", "Event roles updated");
    }

}
