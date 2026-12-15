package com.bhc.bootfeet.dto;

import com.bhc.bootfeet.entity.PaymentStatus;
import java.math.BigDecimal;
import java.util.List;

public record RegistrationResponse(
        String registrationCode,
        PaymentStatus paymentStatus,
        BigDecimal totalAmount,
        String utrNumber,
        String rejectionReason,
        List<EventSummary> events
) {
    public record EventSummary(
            Long id,
            String title,
            String eventDate,
            String eventTime,
            String venue,
            BigDecimal fee
    ) {}
}
