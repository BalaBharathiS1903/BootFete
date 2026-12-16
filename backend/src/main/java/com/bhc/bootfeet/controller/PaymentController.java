package com.bhc.bootfeet.controller;

import com.bhc.bootfeet.dto.PaymentVerifyRequest;
import com.bhc.bootfeet.dto.RazorpayOrderResponse;
import com.bhc.bootfeet.service.RazorpayService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private final RazorpayService razorpayService;

    public PaymentController(RazorpayService razorpayService) {
        this.razorpayService = razorpayService;
    }

    @PostMapping("/create-order/{registrationCode}")
    public RazorpayOrderResponse createOrder(@PathVariable String registrationCode) {
        return razorpayService.createOrder(registrationCode);
    }

    @PostMapping("/verify")
    public Map<String, String> verifyPayment(@Valid @RequestBody PaymentVerifyRequest request) {
        razorpayService.verifyAndMarkPaid(request);
        return Map.of("status", "PAID", "message", "Payment verified and registration confirmed");
    }

    @PostMapping("/webhook")
    public Map<String, String> webhook(
            @RequestBody String payload,
            @RequestHeader(value = "X-Razorpay-Signature", required = false) String signature) {
        if (signature == null || signature.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Missing X-Razorpay-Signature header");
        }
        razorpayService.handleWebhook(payload, signature);
        return Map.of("status", "ok");
    }
}
