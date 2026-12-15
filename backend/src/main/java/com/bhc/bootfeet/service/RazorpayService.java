package com.bhc.bootfeet.service;

import com.bhc.bootfeet.dto.PaymentVerifyRequest;
import com.bhc.bootfeet.dto.RazorpayOrderResponse;
import com.bhc.bootfeet.entity.PaymentStatus;
import com.bhc.bootfeet.entity.Registration;
import com.bhc.bootfeet.repository.RegistrationRepository;
import com.razorpay.Order;
import com.razorpay.RazorpayClient;
import com.razorpay.Utils;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Service
public class RazorpayService {

    private static final Logger log = LoggerFactory.getLogger(RazorpayService.class);

    private final RegistrationRepository registrationRepository;
    private final EmailService emailService;

    @Value("${app.razorpay.key-id:}")
    private String keyId;

    @Value("${app.razorpay.key-secret:}")
    private String keySecret;

    @Value("${app.razorpay.webhook-secret:}")
    private String webhookSecret;

    public RazorpayService(RegistrationRepository registrationRepository, EmailService emailService) {
        this.registrationRepository = registrationRepository;
        this.emailService = emailService;
    }

    @Transactional
    public RazorpayOrderResponse createOrder(String registrationCode) {
        Registration reg = registrationRepository.findByRegistrationCode(registrationCode.trim().toUpperCase())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Registration not found"));

        if (reg.getPaymentStatus() == PaymentStatus.PAID || reg.getPaymentStatus() == PaymentStatus.FREE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Registration is already paid");
        }
        if (keyId.isBlank() || keySecret.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Razorpay keys are not configured");
        }

        long amountPaise = reg.getTotalAmount().multiply(BigDecimal.valueOf(100)).longValueExact();

        try {
            RazorpayClient client = new RazorpayClient(keyId, keySecret);
            JSONObject orderReq = new JSONObject();
            orderReq.put("amount", amountPaise);
            orderReq.put("currency", "INR");
            orderReq.put("receipt", reg.getRegistrationCode());

            Order order = client.orders.create(orderReq);
            String orderId = order.get("id");

            reg.setRazorpayOrderId(orderId);
            registrationRepository.save(reg);

            return new RazorpayOrderResponse(
                    keyId,
                    orderId,
                    amountPaise,
                    "INR",
                    reg.getRegistrationCode(),
                    reg.getTotalAmount()
            );
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Failed to create Razorpay order: " + ex.getMessage());
        }
    }

    @Transactional
    public void verifyAndMarkPaid(PaymentVerifyRequest req) {
        if (keySecret.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Razorpay key secret not configured");
        }

        Registration reg = registrationRepository.findByRazorpayOrderId(req.razorpayOrderId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));

        if (reg.getPaymentStatus() == PaymentStatus.PAID) {
            return;
        }

        try {
            JSONObject attrs = new JSONObject();
            attrs.put("razorpay_order_id", req.razorpayOrderId());
            attrs.put("razorpay_payment_id", req.razorpayPaymentId());
            attrs.put("razorpay_signature", req.razorpaySignature());

            boolean valid = Utils.verifyPaymentSignature(attrs, keySecret);
            if (!valid) {
                reg.setPaymentStatus(PaymentStatus.FAILED);
                registrationRepository.save(reg);
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid payment signature");
            }

            markPaidIdempotent(reg, req.razorpayPaymentId(), req.razorpaySignature());
        } catch (ResponseStatusException rse) {
            throw rse;
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Signature verification failed: " + ex.getMessage());
        }
    }

    @Transactional
    public void handleWebhook(String payload, String signature) {
        if (webhookSecret.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Webhook secret not configured");
        }

        try {
            boolean valid = Utils.verifyWebhookSignature(payload, signature, webhookSecret);
            if (!valid) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid webhook signature");
            }

            JSONObject json = new JSONObject(payload);
            String event = json.optString("event", "");
            if ("payment.captured".equals(event) || "order.paid".equals(event)) {
                JSONObject paymentEntity = json.getJSONObject("payload")
                        .getJSONObject("payment")
                        .getJSONObject("entity");
                String orderId = paymentEntity.optString("order_id", "");
                String paymentId = paymentEntity.optString("id", "");

                if (!orderId.isBlank()) {
                    registrationRepository.findByRazorpayOrderId(orderId)
                            .ifPresent(reg -> markPaidIdempotent(reg, paymentId, "WEBHOOK_VERIFIED"));
                }
            }
        } catch (ResponseStatusException rse) {
            throw rse;
        } catch (Exception ex) {
            log.error("Razorpay webhook processing error: {}", ex.getMessage());
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid webhook payload");
        }
    }

    private void markPaidIdempotent(Registration reg, String paymentId, String signature) {
        if (reg.getPaymentStatus() == PaymentStatus.PAID) {
            return;
        }
        reg.setPaymentStatus(PaymentStatus.PAID);
        reg.setPaymentMode("RAZORPAY");
        reg.setRazorpayPaymentId(paymentId);
        reg.setRazorpaySignature(signature);
        reg.setPaidAt(LocalDateTime.now());
        registrationRepository.save(reg);

        if (!reg.isEmailSent()) {
            emailService.sendConfirmationEmail(reg.getId());
        }
    }
}
