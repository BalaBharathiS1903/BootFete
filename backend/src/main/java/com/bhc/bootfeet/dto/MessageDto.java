package com.bhc.bootfeet.dto;

import com.bhc.bootfeet.entity.RecipientScope;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

public class MessageDto {

    public record SendMessageRequest(
            @NotNull(message = "Event ID is required") Long eventId,
            Long registrationId,
            Long recipientUserId,
            @NotNull(message = "Recipient scope is required") RecipientScope recipientScope,
            String subject,
            @NotBlank(message = "Message body is required") String body,
            Boolean sendEmail
    ) {}

    public record MessageView(
            Long id,
            Long eventId,
            String eventTitle,
            Long registrationId,
            String registrationCode,
            Long senderUserId,
            String senderUsername,
            String senderFullName,
            String senderRole,
            Long recipientUserId,
            String recipientUsername,
            RecipientScope recipientScope,
            String subject,
            String body,
            boolean sentViaEmail,
            LocalDateTime createdAt
    ) {}
}
