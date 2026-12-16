package com.bhc.bootfeet.dto;

import com.bhc.bootfeet.entity.PaymentStatus;
import com.bhc.bootfeet.entity.Registration;
import com.bhc.bootfeet.entity.RegistrationSource;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record AdminRegistrationDto(
        Long id,
        String registrationCode,
        String registerNo,
        String name,
        String college,
        String department,
        String year,
        String email,
        String phone,
        List<String> eventTitles,
        BigDecimal totalAmount,
        RegistrationSource source,
        PaymentStatus paymentStatus,
        String paymentMode,
        String utrNumber,
        String paymentScreenshotUrl,
        String rejectionReason,
        String razorpayPaymentId,
        boolean emailSent,
        LocalDateTime createdAt,
        LocalDateTime paidAt
) {
    public static AdminRegistrationDto fromEntity(Registration r) {
        List<String> titles = r.getRegistrationEvents().stream()
                .map(re -> re.getEvent().getTitle())
                .toList();
        String screenshotEndpoint = (r.getPaymentScreenshotUrl() != null && !r.getPaymentScreenshotUrl().isBlank())
                ? "/api/admin/registrations/" + r.getId() + "/screenshot"
                : null;
        return new AdminRegistrationDto(
                r.getId(),
                r.getRegistrationCode(),
                r.getStudent().getRegisterNo(),
                r.getStudent().getName(),
                r.getStudent().getCollege(),
                r.getStudent().getDepartment(),
                r.getStudent().getYear(),
                r.getStudent().getEmail(),
                r.getStudent().getPhone(),
                titles,
                r.getTotalAmount(),
                r.getSource(),
                r.getPaymentStatus(),
                r.getPaymentMode(),
                r.getUtrNumber(),
                screenshotEndpoint,
                r.getRejectionReason(),
                r.getRazorpayPaymentId(),
                r.isEmailSent(),
                r.getCreatedAt(),
                r.getPaidAt()
        );
    }
}
