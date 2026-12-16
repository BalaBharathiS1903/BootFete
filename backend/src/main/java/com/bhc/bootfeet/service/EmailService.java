package com.bhc.bootfeet.service;

import com.bhc.bootfeet.entity.Event;
import com.bhc.bootfeet.entity.PaymentStatus;
import com.bhc.bootfeet.entity.Registration;
import com.bhc.bootfeet.entity.RegistrationEvent;
import com.bhc.bootfeet.entity.Student;
import com.bhc.bootfeet.repository.RegistrationRepository;
import com.bhc.bootfeet.repository.StudentRepository;
import com.bhc.bootfeet.repository.StudentVerificationRepository;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;

@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final JavaMailSender mailSender;
    private final RegistrationRepository registrationRepository;
    private final StudentRepository studentRepository;
    private final StudentVerificationRepository verificationRepository;

    @Value("${spring.mail.username:}")
    private String fromEmail;

    @Value("${spring.mail.password:}")
    private String mailPassword;

    @Value("${app.frontend-url}")
    private String frontendUrl;

    @Value("${app.event.name:BOOTFEET}")
    private String mainEventName;

    public EmailService(
            JavaMailSender mailSender,
            RegistrationRepository registrationRepository,
            StudentRepository studentRepository,
            StudentVerificationRepository verificationRepository) {
        this.mailSender = mailSender;
        this.registrationRepository = registrationRepository;
        this.studentRepository = studentRepository;
        this.verificationRepository = verificationRepository;
    }

    public boolean isMailConfigured() {
        return fromEmail != null && !fromEmail.isBlank() && mailPassword != null && !mailPassword.isBlank();
    }

    public Map<String, Object> getMailStatus() {
        return Map.of(
                "configured", isMailConfigured(),
                "senderEmail", fromEmail != null ? fromEmail : ""
        );
    }

    @Transactional(readOnly = true)
    public Map<String, Object> broadcastEmail(String audience, String subject, String body) {
        if (subject == null || subject.isBlank() || body == null || body.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Subject and message body are required");
        }
        if (!isMailConfigured()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "SMTP password (MAIL_PASSWORD) is not configured for " + fromEmail + ". Set a Gmail App Password and restart the backend."
            );
        }

        Set<String> recipients = new LinkedHashSet<>();
        String mode = audience != null ? audience.trim().toUpperCase(Locale.ROOT) : "ALL_STUDENTS";
        if (!Set.of("ALL_STUDENTS", "PAID_STUDENTS", "APPROVED_STUDENTS").contains(mode)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid audience: " + mode);
        }

        List<String> rawEmails;
        if ("PAID_STUDENTS".equals(mode)) {
            rawEmails = studentRepository.findPaidOrFreeStudentEmails();
        } else if ("APPROVED_STUDENTS".equals(mode)) {
            rawEmails = studentRepository.findApprovedStudentEmails();
        } else {
            rawEmails = studentRepository.findAllStudentEmails();
        }
        rawEmails.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(e -> !e.isBlank())
                .forEach(recipients::add);

        int sent = 0;
        List<String> errors = new ArrayList<>();
        String html = "<div style='font-family:Inter,Arial,sans-serif;max-width:600px;margin:auto;padding:24px;background:#F5F8FC;border-radius:16px;border:1px solid #DCE8F7;color:#1E293B;'>"
                + "<h2 style='margin:0 0 12px;'>" + escapeHtml(mainEventName) + " Update</h2>"
                + "<div style='white-space:pre-line;font-size:14px;line-height:1.6;'>" + escapeHtml(body.trim()) + "</div>"
                + "<p style='margin-top:20px;font-size:12px;color:#64748B;'>Sent by " + escapeHtml(fromEmail) + " · Master of Computer Application, Bishop Heber College, Trichy</p>"
                + "</div>";

        for (String to : recipients) {
            try {
                MimeMessage message = mailSender.createMimeMessage();
                MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
                helper.setFrom(fromEmail);
                helper.setTo(to);
                helper.setSubject("[" + mainEventName + "] " + subject.trim());
                helper.setText(html, true);
                mailSender.send(message);
                sent++;
            } catch (Exception ex) {
                log.error("Failed broadcast email to {}: {}", to, ex.getMessage());
                errors.add(to + ": " + ex.getMessage());
            }
        }

        return Map.of(
                "totalRecipients", recipients.size(),
                "sent", sent,
                "failed", errors.size(),
                "errors", errors
        );
    }

    @Async
    @Transactional
    public void sendConfirmationEmail(Long registrationId) {
        Registration reg = registrationRepository.findById(registrationId).orElse(null);
        if (reg == null) return;

        if (!isMailConfigured()) {
            log.warn("MAIL_USERNAME/MAIL_PASSWORD not configured; skipping confirmation email for {}", reg.getRegistrationCode());
            return;
        }

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(fromEmail);
            helper.setTo(reg.getStudent().getEmail());
            helper.setSubject(mainEventName + " Registration Confirmed - " + reg.getRegistrationCode());
            helper.setText(buildConfirmationHtml(reg), true);
            mailSender.send(message);

            reg.setEmailSent(true);
            registrationRepository.save(reg);
        } catch (Exception ex) {
            log.error("Failed to send confirmation email for {}: {}", reg.getRegistrationCode(), ex.getMessage());
        }
    }

    @Async
    @Transactional(readOnly = true)
    public void sendPaymentLinkEmail(Long registrationId) {
        Registration reg = registrationRepository.findById(registrationId).orElse(null);
        if (reg == null) return;

        if (!isMailConfigured()) {
            log.warn("MAIL_USERNAME/MAIL_PASSWORD not configured; skipping payment link email for {}", reg.getRegistrationCode());
            return;
        }

        String payUrl = frontendUrl + "/pay/" + reg.getRegistrationCode();
        String html = """
                <div style="font-family:Inter,Arial,sans-serif;max-width:600px;margin:auto;padding:24px;background:#FAF9F6;border-radius:16px;border:1px solid #e5e7eb;">
                  <h2 style="margin:0 0 8px;color:#111;">Complete Your %s Payment</h2>
                  <p style="color:#444;">Hi %s (%s),</p>
                  <p style="color:#444;">We received your registration <strong>%s</strong>. Please complete your payment of <strong>₹%s</strong> to confirm your seat.</p>
                  <p style="margin:24px 0;">
                    <a href="%s" style="background:#111;color:#fff;padding:12px 24px;border-radius:999px;text-decoration:none;font-weight:600;">Pay Now</a>
                  </p>
                  <p style="font-size:12px;color:#666;">Or open: %s</p>
                </div>
                """.formatted(
                mainEventName,
                escapeHtml(reg.getStudent().getName()),
                escapeHtml(reg.getStudent().getRegisterNo()),
                escapeHtml(reg.getRegistrationCode()),
                reg.getTotalAmount().toPlainString(),
                payUrl,
                payUrl
        );

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(fromEmail);
            helper.setTo(reg.getStudent().getEmail());
            helper.setSubject(mainEventName + " Complete Payment - " + reg.getRegistrationCode());
            helper.setText(html, true);
            mailSender.send(message);
        } catch (Exception ex) {
            log.error("Failed to send payment link email for {}: {}", reg.getRegistrationCode(), ex.getMessage());
        }
    }

    private String buildConfirmationHtml(Registration reg) {
        StringBuilder eventsHtml = new StringBuilder();
        for (RegistrationEvent re : reg.getRegistrationEvents()) {
            Event e = re.getEvent();
            String mapAnchor = (e.getMapLink() != null && !e.getMapLink().isBlank())
                    ? "<a href=\"" + escapeHtml(e.getMapLink()) + "\" style=\"color:#7c3aed;\">Open Google Maps</a>"
                    : "CS Block, Bishop Heber College, Trichy";
            eventsHtml.append("""
                    <div style="background:#ffffff;border:1px solid #e5e7eb;border-radius:12px;padding:14px;margin-bottom:12px;">
                      <div style="font-weight:700;font-size:16px;color:#111;">%s</div>
                      <div style="font-size:13px;color:#444;margin-top:4px;">Date: %s | Time: %s</div>
                      <div style="font-size:13px;color:#444;">Venue: %s (%s)</div>
                      <div style="font-size:13px;color:#444;">Coordinator: %s (%s)</div>
                    </div>
                    """.formatted(
                    escapeHtml(e.getTitle()),
                    e.getEventDate(),
                    escapeHtml(e.getEventTime()),
                    escapeHtml(e.getVenue()),
                    mapAnchor,
                    escapeHtml(e.getCoordinatorName()),
                    escapeHtml(e.getCoordinatorPhone())
            ));
        }

        return """
                <div style="font-family:Inter,Arial,sans-serif;max-width:620px;margin:auto;padding:24px;background:#FAF9F6;border-radius:16px;border:1px solid #e5e7eb;">
                  <h2 style="margin:0 0 8px;color:#111;">%s Registration Confirmed!</h2>
                  <p style="color:#444;">Hi <strong>%s</strong> (%s), your registration is confirmed.</p>
                  <div style="background:#111;color:#fff;padding:12px 16px;border-radius:10px;display:inline-block;margin:12px 0;font-weight:700;">
                    Registration ID: %s
                  </div>
                  <p style="color:#444;font-size:14px;">Amount Paid: <strong>₹%s</strong> (%s)</p>
                  <h3 style="margin:18px 0 10px;color:#111;">Registered Events</h3>
                  %s
                  <p style="font-size:12px;color:#666;margin-top:20px;">Master of Computer Application, Bishop Heber College, Trichy</p>
                </div>
                """.formatted(
                mainEventName,
                escapeHtml(reg.getStudent().getName()),
                escapeHtml(reg.getStudent().getRegisterNo()),
                escapeHtml(reg.getRegistrationCode()),
                reg.getTotalAmount().toPlainString(),
                reg.getPaymentStatus().name(),
                eventsHtml.toString()
        );
    }

    @Async
    public void sendStudentPortalCredentials(String toEmail, String studentName, String eventTitle, String username, String tempPassword) {
        sendStudentPortalCredentialsSync(toEmail, studentName, eventTitle, username, tempPassword);
    }

    public String sendStudentPortalCredentialsSync(String toEmail, String studentName, String eventTitle, String username, String tempPassword) {
        if (!isMailConfigured()) {
            String msg = "MAIL_USERNAME/MAIL_PASSWORD not configured";
            log.info("{}; skipping credentials email for {}", msg, toEmail);
            return msg;
        }
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(fromEmail);
            helper.setTo(toEmail);
            helper.setSubject("[" + mainEventName + "] Your One-Time Password (OTP) - " + eventTitle);
            helper.setText(
                    "<div style='font-family:Inter,Arial,sans-serif;color:#1E293B;max-width:600px;margin:auto;padding:24px;background:#F5F8FC;border-radius:16px;border:1px solid #DCE8F7;'>" +
                    "<h2 style='margin:0 0 10px;'>Welcome to " + escapeHtml(mainEventName) + " Student Portal!</h2>" +
                    "<p>Hi <b>" + escapeHtml(studentName) + "</b>, use the One-Time Password (OTP) below for <b>" + escapeHtml(eventTitle) + "</b>.</p>" +
                    "<div style='background:#FFFFFF;border:1px solid #DCE8F7;padding:16px;border-radius:12px;margin:16px 0;'>" +
                    "<div style='margin-bottom:6px;'><b>Login URL:</b> <a href='" + escapeHtml(frontendUrl) + "/login'>" + escapeHtml(frontendUrl) + "/login</a></div>" +
                    "<div style='margin-bottom:6px;'><b>Student ID / Username:</b> " + escapeHtml(username) + "</div>" +
                    "<div><b>One-Time Password (OTP):</b> " + escapeHtml(tempPassword) + "</div>" +
                    "</div>" +
                    "<p style='font-size:13px;color:#475569;'>This OTP is valid for a single login. When you sign out, a new OTP will be sent to your email automatically.</p></div>",
                    true
            );
            mailSender.send(message);
            return null;
        } catch (Exception ex) {
            log.error("Failed to send credentials email to {}", toEmail, ex);
            return ex.getMessage();
        }
    }

    public String sendStaffCredentialsSync(String toEmail, String staffName, String username, String tempPassword) {
        if (!isMailConfigured()) {
            String msg = "MAIL_USERNAME/MAIL_PASSWORD not configured";
            log.info("{}; skipping staff credentials email for {}", msg, toEmail);
            return msg;
        }
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(fromEmail);
            helper.setTo(toEmail);
            helper.setSubject("[" + mainEventName + "] Team Lead Portal Credentials");
            helper.setText(
                    "<div style='font-family:Inter,Arial,sans-serif;color:#1E293B;max-width:600px;margin:auto;padding:24px;background:#F5F8FC;border-radius:16px;border:1px solid #DCE8F7;'>" +
                    "<h2 style='margin:0 0 10px;'>Welcome to " + escapeHtml(mainEventName) + " Team Lead Portal</h2>" +
                    "<p>Hi <b>" + escapeHtml(staffName) + "</b>, your Team Lead account has been provisioned.</p>" +
                    "<div style='background:#FFFFFF;border:1px solid #DCE8F7;padding:16px;border-radius:12px;margin:16px 0;'>" +
                    "<div style='margin-bottom:6px;'><b>Login URL:</b> <a href='" + escapeHtml(frontendUrl) + "/login'>" + escapeHtml(frontendUrl) + "/login</a></div>" +
                    "<div style='margin-bottom:6px;'><b>Username:</b> " + escapeHtml(username) + "</div>" +
                    "<div><b>Temporary Password:</b> " + escapeHtml(tempPassword) + "</div>" +
                    "</div>" +
                    "<p style='font-size:13px;color:#475569;'>You will be required to change this temporary password upon first sign-in.</p></div>",
                    true
            );
            mailSender.send(message);
            return null;
        } catch (Exception ex) {
            log.error("Failed to send staff credentials email to {}", toEmail, ex);
            return ex.getMessage();
        }
    }

    private String escapeHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
