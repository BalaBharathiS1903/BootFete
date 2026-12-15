package com.bhc.bootfeet.dto;

import java.math.BigDecimal;

public record RazorpayOrderResponse(
        String keyId,
        String orderId,
        long amountPaise,
        String currency,
        String registrationCode,
        BigDecimal totalAmount
) {}
