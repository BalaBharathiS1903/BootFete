package com.bhc.bootfeet.dto;

import com.bhc.bootfeet.entity.PaymentStatus;
import java.math.BigDecimal;
import java.util.List;

public record PayLookupResponse(
        String registrationCode,
        String registerNo,
        PaymentStatus paymentStatus,
        BigDecimal totalAmount,
        String upiId,
        String upiName,
        String qrImageUrl,
        String utrNumber,
        boolean screenshotUploaded,
        String paymentScreenshotUrl,
        String rejectionReason,
        List<RegistrationResponse.EventSummary> events
) {}
