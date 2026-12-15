package com.bhc.bootfeet.dto;

import java.time.LocalDateTime;

public class VerificationDto {

    public record VerificationItem(
            Long id,
            Long registrationId,
            String registrationCode,
            Long eventId,
            String eventTitle,
            Long studentId,
            String registerNo,
            String studentName,
            String college,
            String department,
            String year,
            String email,
            String phone,
            String paymentStatus,
            String source,
            String teamLeadStatus,
            String teamLeadNotes,
            String adminStatus,
            String adminNotes,
            boolean portalAccountReady,
            String portalUsername,
            LocalDateTime verifiedAt,
            LocalDateTime approvedAt
    ) {}

    public record ActionRequest(String notes) {}

    public record MessageRequest(String message) {}

    public record MessageItem(
            Long id,
            Long senderUserId,
            String senderUsername,
            String senderRole,
            String message,
            LocalDateTime createdAt
    ) {}
}
