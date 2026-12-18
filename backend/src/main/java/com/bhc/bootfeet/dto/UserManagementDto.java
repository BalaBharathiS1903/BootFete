package com.bhc.bootfeet.dto;

import com.bhc.bootfeet.entity.RoleName;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

public class UserManagementDto {

    public record CreateUserRequest(
            @NotBlank(message = "Full name is required") @Size(max=120) String fullName,
            @jakarta.validation.constraints.Pattern(regexp="[a-zA-Z0-9_-]{1,80}") String username,
            @NotBlank(message = "Email is required") @Email(message = "Invalid email") String email,
            @NotNull(message = "Role is required") RoleName role,
            @Size(max=40) String staffCode,
            @Size(max=100) String department,
            @Size(max=25) String phone,
            Long assignedEventId
    ) {}

    public record UpdateUserRequest(
            @Email @Size(max=150) String email,
            @NotBlank(message = "Full name is required") @Size(max=120) String fullName,
            @Size(max=40) String staffCode,
            @Size(max=100) String department,
            @Size(max=25) String phone,
            Boolean active,
            RoleName role,
            Long assignedEventId
    ) {}

    public record AssignEventRolesRequest(
            Long eventHeadUserId
    ) {}

    public record UserView(
            Long id,
            String username,
            @Size(max=120) String fullName,
            String email,
            RoleName role,
            @Size(max=100) String department,
            @Size(max=40) String staffCode,
            @Size(max=25) String phone,
            boolean active,
            Long assignedEventId,
            String assignedEventTitle,
            LocalDateTime createdAt
    ) {}
}
