package com.bhc.bootfeet.dto;

import com.bhc.bootfeet.entity.RegistrationStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public class WorkflowDto {


    public record ApproveRequest(String notes) {}

    public record RejectRequest(
            @NotBlank(message = "Rejection reason is required") @jakarta.validation.constraints.Size(max=500) String reason,
            Boolean notifyStudent
    ) {}

    public record CancelRequest(String reason) {}

    public record QualifyRequest(@NotNull Boolean qualified) {}

    public record CheckInRequest(@NotNull Boolean checkedIn) {}

    public record AdminOverrideRequest(
            @NotNull(message = "Target status is required") RegistrationStatus targetStatus,
            @NotBlank(message = "Override reason is required for audit logging") String reason
    ) {}

    public record ResolveConflictRequest(
            @NotBlank(message = "Action is required (RETRY, OVERRIDE, or DISMISS)") String action,
            String reason
    ) {}
}
