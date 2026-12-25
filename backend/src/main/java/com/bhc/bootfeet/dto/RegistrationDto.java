package com.bhc.bootfeet.dto;

import com.bhc.bootfeet.entity.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.time.LocalDateTime;
import java.util.List;

public class RegistrationDto {
    public record DepartmentEntry(
            @Valid @NotNull MemberInput student,
            @NotEmpty @Size(max = 2, message = "Maximum 2 events allowed") List<@NotNull Long> eventIds,
            java.util.Map<Long, java.util.Map<String, String>> formAnswers,
            @Size(max = 2) java.util.Map<Long, @NotNull @Size(max = 500) String> eventDetails
    ) {}

    public record DepartmentRequest(
            @NotBlank @Pattern(regexp = "Shift I|Shift II", message = "Select Shift I or Shift II") String shift,
            @Valid @NotEmpty @Size(max = 10, message = "Maximum 10 department members allowed")
            List<@NotNull DepartmentEntry> members
    ) {}

    public record MemberInput(
            @NotBlank(message = "Member name is required") @Size(max = 120) String name,
            @NotBlank(message = "Member roll/register number is required") @Size(max = 40) String registerNo,
            @Size(max = 180) String college,
            @NotBlank(message = "Member department is required") @Size(max = 100) String department,
            @NotBlank(message = "Member year is required") @Size(max = 20) String year,
            @NotBlank(message = "Member email is required") @Email(message = "Invalid member email") @Size(max = 150) String email,
            @NotBlank(message = "Member phone is required")
            @Pattern(regexp = "^[0-9+\\-\\s]{10,15}$", message = "Invalid member phone number") String phone
    ) {}

    public record RegisterRequest(
            @NotBlank(message = "Name is required") @Size(max = 120) String name,
            @NotBlank(message = "Register/roll number is required") @Size(max = 40) String registerNo,
            @Size(max = 180) String college,
            @NotBlank(message = "Department is required") @Size(max = 100) String department,
            @NotBlank(message = "Year is required") @Size(max = 20) String year,
            @NotBlank(message = "Email is required") @Email(message = "Invalid email address") @Size(max = 150) String email,
            @NotBlank(message = "Phone number is required")
            @Pattern(regexp = "^[0-9+\\-\\s]{10,15}$", message = "Invalid phone number") String phone,
            @NotEmpty(message = "Select at least one event") List<@jakarta.validation.constraints.NotNull Long> eventIds,
            @Size(max = 150) String teamName,
            @Size(max = 40) String teamCode,
            @Valid List<@jakarta.validation.constraints.NotNull MemberInput> members,
            Boolean overrideRules,
            String overrideReason,
            java.util.Map<Long, java.util.Map<String, String>> formAnswers
    ) {
        // Keep the non-website intake channels independent of optional website questions.
        public RegisterRequest(String name, String registerNo, String college, String department, String year,
                String email, String phone, List<Long> eventIds, String teamName, String teamCode,
                List<MemberInput> members, Boolean overrideRules, String overrideReason) {
            this(name, registerNo, college, department, year, email, phone, eventIds, teamName, teamCode,
                    members, overrideRules, overrideReason, null);
        }
    }

    public record TeamMemberView(
            Long studentId,
            String registerNo,
            String name,
            String department,
            String college,
            String year,
            String email,
            String phone,
            boolean isLeader,
            boolean qualified,
            boolean checkedIn,
            String portalUsername
    ) {}

    public record ParticipantDetail(String name, String details) {}

    public record RegistrationView(
            Long id,
            String registrationCode,
            Long eventId,
            String eventTitle, int price,
            EventType eventType,
            Long studentId,
            String registerNo,
            String studentName,
            String college,
            String department,
            String shift,
            List<ParticipantDetail> eventDetails,
            String year,
            String email,
            String phone,
            Long teamId,
            String teamCode,
            String teamName,
            String teamAccessToken,
            List<TeamMemberView> teamMembers,
            List<EventDto.RoundView> rounds,
            RegistrationStatus status,
            RegistrationSource source,
            String notes,
            String rejectionReason,
            boolean notifyStudent,
            String overrideReason,
            String overrideByUsername,
            boolean emailSent,
            boolean qualified,
            boolean checkedIn,
            LocalDateTime checkedInAt,
            String portalUsername,
            LocalDateTime confirmedAt,
            LocalDateTime cancelledAt,
            LocalDateTime createdAt
    ) {}

    public record RegisterBatchResponse(
            List<RegistrationView> registrations,
            String teamCode,
            String teamAccessToken,
            String teamPagePath
    ) {}

    // Public status and team links must not serialize the staff registration DTO.
    public record PublicRegistration(
            Long id, String registrationCode, Long eventId, String eventTitle, int price,
            String studentName, String registerNo, String teamCode, String teamName, String teamAccessToken,
            List<EventDto.RoundView> rounds, RegistrationStatus status, String rejectionReason,
            boolean qualified, boolean checkedIn, String portalUsername) {
        public static PublicRegistration from(RegistrationView view) {
            return new PublicRegistration(view.id(), view.registrationCode(), view.eventId(), view.eventTitle(), view.price(),
                    view.studentName(), view.registerNo(), view.teamCode(), view.teamName(), null,
                    view.rounds(), view.status(), view.notifyStudent() ? view.rejectionReason() : null,
                    view.qualified(), view.checkedIn(), view.portalUsername());
        }
    }

    public record PublicBatchResponse(List<PublicRegistration> registrations, String teamCode,
                                      String teamAccessToken, String teamPagePath) {}

    public record TeamPageView(
            Long teamId,
            String teamCode,
            String accessToken,
            String teamName,
            String leaderName,
            String leaderRegisterNo,
            List<TeamMemberView> members,
            List<PublicRegistration> registrations,
            List<MessageDto.MessageView> messages
    ) {}

    public record ConflictView(
            Long id,
            Long eventId,
            String eventTitle,
            String eventTitleRaw,
            RegistrationSource source,
            String studentName,
            String registerNo,
            String email,
            String phone,
            String department,
            String college,
            String year,
            String teamName,
            String membersJson,
            String conflictReason,
            ConflictStatus status,
            String resolvedByUsername,
            LocalDateTime resolvedAt,
            LocalDateTime createdAt
    ) {}
}
