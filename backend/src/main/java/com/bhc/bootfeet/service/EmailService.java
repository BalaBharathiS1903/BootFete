package com.bhc.bootfeet.service;

import com.bhc.bootfeet.entity.Event;
import com.bhc.bootfeet.entity.Registration;
import com.bhc.bootfeet.entity.RegistrationStatus;
import com.bhc.bootfeet.entity.Round;
import com.bhc.bootfeet.entity.Student;
import com.bhc.bootfeet.entity.StudentEvent;
import com.bhc.bootfeet.repository.RegistrationRepository;
import com.bhc.bootfeet.repository.StudentEventRepository;
import com.bhc.bootfeet.repository.StudentRepository;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import com.bhc.bootfeet.repository.MessageRepository;

@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

    public record CredentialRecipient(String email, String studentName, String registerNo, String username) {}

    public record RoundSummaryLine(String roundType, String date, String startTime, String endTime, String venue, String building) {}

    public record ConfirmationMailRequest(
            Long registrationId,
            java.time.LocalDateTime confirmedAt,
            String registrationCode,
            String eventTitle,
            String eventType,
            String teamName,
            String teamCode,
            String teamAccessToken,
            int price,
            List<RoundSummaryLine> rounds,
            List<CredentialRecipient> recipients
    ) {}

    @org.springframework.beans.factory.annotation.Autowired private AuditService audit;
    @org.springframework.beans.factory.annotation.Autowired private com.bhc.bootfeet.repository.UserRepository users;
    @org.springframework.beans.factory.annotation.Autowired private org.springframework.transaction.support.TransactionTemplate transaction;
    private final MessageRepository messages;
    private final JavaMailSender mailSender;
    private final RegistrationRepository registrationRepository;
    private final StudentRepository studentRepository;
    private final StudentEventRepository studentEventRepository;

    @Value("${app.mail.from}")
    private String fromEmail;
    @Value("${spring.mail.properties.mail.smtp.auth:true}")
    private boolean smtpAuth;

    @Value("${spring.mail.password:}")
    private String mailPassword;

    @Value("${app.frontend-url}")
    private String frontendUrl;

    @Value("${app.event.name:BOOTFETE}")
    private String mainEventName;

    public EmailService(
            MessageRepository messages,
            JavaMailSender mailSender,
            RegistrationRepository registrationRepository,
            StudentRepository studentRepository,
            StudentEventRepository studentEventRepository) {
        this.messages = messages;
        this.mailSender = mailSender;
        this.registrationRepository = registrationRepository;
        this.studentRepository = studentRepository;
        this.studentEventRepository = studentEventRepository;
    }

    public boolean isMailConfigured() {
        return fromEmail != null && !fromEmail.isBlank()
                && (!smtpAuth || (mailPassword != null && !mailPassword.isBlank()));
    }

    public Map<String, Object> getMailStatus() {
        return Map.of(
                "configured", isMailConfigured(),
                "senderEmail", fromEmail != null ? fromEmail : ""
        );
    }

    public void trackDelivery(Long messageId, List<Supplier<CompletableFuture<Boolean>>> sends) {
        AtomicInteger remaining = new AtomicInteger(sends.size());
        for (var send : sends) {
            runAfterCommit(() -> send.get().thenAccept(sent -> {
                if (sent && remaining.decrementAndGet() == 0) messages.markSent(messageId);
            }).exceptionally(error -> {
                log.error("Could not record mail outcome for message {}", messageId);
                return null;
            }));
        }
    }

    public void runAfterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    try {
                        action.run();
                    } catch (RuntimeException ex) {
                        log.error("Post-commit mail dispatch failed ({})", ex.getClass().getSimpleName());
                    }
                }
            });
        } else {
            action.run();
        }
    }

    @Value("${app.admin.email}")
    private String adminEmail;

    @Async
    public void alertAdmin(String subject, String summary, String id) {
        deliver(adminEmail,subject,summary,"ADMIN_ALERT",id);
    }

    private boolean deliver(String to, String subject, String body, String kind, String id) {
        boolean sent = false;
        if (isMailConfigured() && to != null && !to.isBlank()) {
            for (int attempt = 0; attempt < 2; attempt++) {
                try {
                    MimeMessage message = mailSender.createMimeMessage();
                    var helper = new MimeMessageHelper(message, true, "UTF-8");
                    helper.setFrom(fromEmail);
                    helper.setTo(to);
                    String prefix = "LOGIN_MAIL".equals(kind) ? "" : "[" + mainEventName + "] ";
                    helper.setSubject(prefix + subject.replaceAll("[\\r\\n]", " "));
                    String html = "<div style='background:#EDF2F8;padding:24px;font:16px/1.6 Arial;color:#363D4E'>"
                            + "<div style='max-width:580px;margin:auto;background:white;padding:28px;border-radius:22px'>"
                            + "<b>BOOTFETE 2027 · MCA</b><h2>" + escapeHtml(subject) + "</h2>"
                            + escapeHtml(body).replace("\n","<br>") + "<p><a href='" + escapeHtml(frontendUrl)
                            + "/login'>Open the portal</a></p>Bishop Heber College, Trichy</div></div>";
                    helper.setText(body + "\n\n" + frontendUrl + "/login", html);
                    mailSender.send(message);
                    sent = true;
                    break;
                } catch (org.springframework.mail.MailAuthenticationException | jakarta.mail.MessagingException permanent) {
                    break;
                } catch (org.springframework.mail.MailException transientFailure) {
                    // Retry a transport failure once. Exception text may contain message content.
                }
            }
        }
        audit.log(null,"SYSTEM",sent ? "MAIL_SENT" : "MAIL_FAILED",kind,id,"SMTP delivery");
        // Never forward message contents or recurse on an alert delivery failure.
        if (!sent && !"ADMIN_ALERT".equals(kind) && !adminEmail.equalsIgnoreCase(to))
            deliver(adminEmail,"Email delivery failed","Delivery failed for " + kind + " record " + id
                    + ". Check the mail settings and audit log.", "ADMIN_ALERT",id);
        return sent;
    }

    @Async
    public void sendCode(Long id, String hash, String email, String name, String username,
                         String event, String code, int minutes, java.time.Instant expires) {
        String deadline = java.time.format.DateTimeFormatter.ofPattern("h:mm:ss a", java.util.Locale.ENGLISH)
                .withZone(java.time.ZoneId.of("Asia/Kolkata")).format(expires);
        String body = "Hi " + name + ",\n\n" + (event == null ? "" : "Event · " + event + "\n")
                + "User ID: " + username + "\nYour OTP: " + code + "\nUse once within " + minutes
                + " minutes. Expires at " + deadline + " IST. No password is needed.\nSign in at " + frontendUrl + "/login";
        boolean sent = deliver(email, "BOOTFETE 2027 login code", body, "LOGIN_MAIL", id.toString());
        transaction.executeWithoutResult(tx -> users.findLockedById(id).ifPresent(u -> u.delivered(hash, sent)));
    }

    @Async
    public void sendConfirmationEmails(ConfirmationMailRequest p) {
        boolean allSent = !p.recipients().isEmpty();
        for (var recipient : p.recipients()) {
            if (!registrationRepository.existsByIdAndStatusAndConfirmedAt(
                    p.registrationId(), RegistrationStatus.CONFIRMED, p.confirmedAt())) return;
            StringBuilder body = new StringBuilder("Hi " + recipient.studentName() + ",\n\nYou're confirmed for "
                    + p.eventTitle() + " · " + p.registrationCode() + ".\nUser ID: " + recipient.username()
                    + "\nRegistration costs ₹150 per participant, once across all events."
                    + "\nSign in with the OTP sent to your registered email.\n");
            if (p.teamName() != null) {
                body.append("\nTeam: ").append(p.teamName()).append(" · ").append(p.teamCode()).append("\n")
                    .append(String.join(", ",p.recipients().stream().map(CredentialRecipient::studentName).toList()))
                    .append("\n").append(frontendUrl).append("/team/").append(p.teamAccessToken()).append("\n");
            }
            for (var round : p.rounds()) {
                body.append("\n").append(round.roundType()).append(" · ").append(round.date())
                    .append(" · ").append(round.startTime()).append("–").append(round.endTime())
                    .append(" IST · ").append(round.building()).append(" ").append(round.venue());
            }
            allSent &= deliver(recipient.email(), "Confirmed · " + p.eventTitle(), body.toString(),
                    "REGISTRATION", p.registrationId().toString());
        }
        if (allSent) registrationRepository.markConfirmationSent(p.registrationId(), p.confirmedAt());
    }

    @Async
    public CompletableFuture<Boolean> sendRejectionEmail(String to, String name, String event, String code, String reason) {
        return CompletableFuture.completedFuture(deliver(to, "Registration update · " + event,
                "Hi " + name + ",\nYour registration " + code + " was rejected.\n" + reason,"REGISTRATION",code));
    }

    @Async
    public CompletableFuture<Boolean> sendNotificationMessageEmail(String to, String subject, String event,
                                                                  String sender, String role, String body) {
        return CompletableFuture.completedFuture(deliver(to, subject == null ? "Event update" : subject,
                event + " · " + sender + " (" + role + ")\n\n" + body, "MESSAGE", null));
    }

    public Map<String, Object> broadcastEmail(String audience, Long eventId, String subject, String body) {
        if (subject == null || subject.isBlank() || body == null || body.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Subject and message body are required");
        }
        if (!isMailConfigured()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Email delivery is not configured"
            );
        }

        Set<String> recipients = new LinkedHashSet<>();
        String mode = audience != null ? audience.trim().toUpperCase(java.util.Locale.ROOT) : "";

        if ("EVENT_STUDENTS".equals(mode)) {
            if (eventId == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select an event");
            studentEventRepository.findByEventIdOrderByCreatedAtDesc(eventId).stream()
                    .filter(se -> se.getStatus().consumesSlot())
                    .map(se -> se.getStudent().getEmail())
                    .filter(Objects::nonNull)
                    .map(String::trim)
                    .filter(e -> !e.isBlank())
                    .forEach(recipients::add);
        } else if ("CONFIRMED_STUDENTS".equals(mode)) {
            List<StudentEvent> confirmed = (eventId != null)
                    ? studentEventRepository.findByEventIdAndStatus(eventId, RegistrationStatus.CONFIRMED)
                    : studentEventRepository.findAll().stream()
                        .filter(se -> se.getStatus() == RegistrationStatus.CONFIRMED)
                        .toList();
            confirmed.stream()
                    .map(se -> se.getStudent().getEmail())
                    .filter(Objects::nonNull)
                    .map(String::trim)
                    .filter(e -> !e.isBlank())
                    .forEach(recipients::add);
        } else if ("ALL_STUDENTS".equals(mode)) {
            studentRepository.findAll().stream()
                    .map(Student::getEmail)
                    .filter(Objects::nonNull)
                    .map(String::trim)
                    .filter(e -> !e.isBlank())
                    .forEach(recipients::add);
        } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown broadcast audience");
        }

        int sent = 0;
        List<String> errors = new ArrayList<>();
        for (String to : recipients) {
            if (deliver(to, subject, body, "BROADCAST", String.valueOf(eventId))) sent++;
            else errors.add("Delivery failed for recipient " + (errors.size()+1));
        }
        return Map.of(
                "totalRecipients", recipients.size(),
                "sent", sent,
                "failed", errors.size(),
                "errors", errors
        );
    }

    public static List<RoundSummaryLine> toRoundLines(Event event) {
        if (event.getRounds() == null) return List.of();
        return event.getRounds().stream()
                .map(r -> new RoundSummaryLine(
                        r.getRoundType().label(),
                        r.getRoundDate().toString(),
                        r.getStartTime().format(TIME_FMT),
                        r.getEndTime().format(TIME_FMT),
                        r.getVenue().getName(),
                        r.getVenue().getBuilding() != null ? r.getVenue().getBuilding() : ""
                ))
                .toList();
    }

    private String escapeHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
