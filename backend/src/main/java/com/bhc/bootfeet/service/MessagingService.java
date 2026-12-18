package com.bhc.bootfeet.service;

import com.bhc.bootfeet.dto.MessageDto;
import com.bhc.bootfeet.entity.*;
import com.bhc.bootfeet.repository.*;
import com.bhc.bootfeet.security.AuthenticatedUser;
import com.bhc.bootfeet.security.EventAccessGuard;
import com.bhc.bootfeet.security.StudentAccessGuard;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;

@Service
public class MessagingService {

    private final MessageRepository messageRepository;
    private final EventRepository eventRepository;
    private final RegistrationRepository registrationRepository;
    private final StudentEventRepository studentEventRepository;
    private final UserRepository userRepository;
    private final NotificationRepository notificationRepository;
    private final EventAccessGuard eventAccessGuard;
    private final StudentAccessGuard studentAccessGuard;
    private final EmailService emailService;
    private final ApplicationEventPublisher publisher;

    public MessagingService(
            MessageRepository messageRepository,
            EventRepository eventRepository,
            RegistrationRepository registrationRepository,
            StudentEventRepository studentEventRepository,
            UserRepository userRepository,
            NotificationRepository notificationRepository,
            EventAccessGuard eventAccessGuard,
            StudentAccessGuard studentAccessGuard,
            EmailService emailService,
            ApplicationEventPublisher publisher) {
        this.publisher = publisher;
        this.messageRepository = messageRepository;
        this.eventRepository = eventRepository;
        this.registrationRepository = registrationRepository;
        this.studentEventRepository = studentEventRepository;
        this.userRepository = userRepository;
        this.notificationRepository = notificationRepository;
        this.eventAccessGuard = eventAccessGuard;
        this.studentAccessGuard = studentAccessGuard;
        this.emailService = emailService;
    }

    @Transactional
    public MessageDto.MessageView sendMessage(AuthenticatedUser principal, MessageDto.SendMessageRequest req) {
        Event event = eventRepository.findWithDetailsById(req.eventId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found"));
        User sender = userRepository.findWithRoleById(principal.userId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Sender not found"));

        String role = principal.role();
        RecipientScope scope = req.recipientScope();

        if ("EVENT_HEAD".equals(role)) {
            eventAccessGuard.assertEventLeadAccess(principal, event.getId());
            if (scope != RecipientScope.STUDENT && scope != RecipientScope.EVENT_STUDENTS) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Event Head can only message students of their own event");
            }
        } else if (!"ADMIN".equals(role)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Students cannot initiate messages");
        }

        Registration registration = null;
        if (req.registrationId() != null) {
            registration = registrationRepository.findWithDetailsById(req.registrationId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Registration not found"));
            if (!registration.getEvent().getId().equals(event.getId())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Registration does not belong to the selected event");
            }
        }

        User recipientUser = null;
        List<String> emailTargets = new ArrayList<>();
        String senderDisplay = sender.getFullName() != null ? sender.getFullName() : sender.getUsername();

        if (scope == RecipientScope.EVENT_HEAD) {
            recipientUser = event.getEventHead();
            if (recipientUser == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No Event Head assigned to " + event.getTitle());
            }
            emailTargets.add(recipientUser.getEmail());
        } else if (scope == RecipientScope.STUDENT) {
            if (registration != null) {
                List<StudentEvent> links = studentEventRepository.findByRegistrationId(registration.getId());
                recipientUser = registration.getStudent().getUser();
                for (StudentEvent se : links) {
                    User member = se.getStudent().getUser();
                    if (member != null && (recipientUser == null || !recipientUser.getId().equals(member.getId()))) {
                        saveNotification(member, "Message (" + event.getTitle() + ")", req.body().trim());
                    }
                    if (se.getStudent().getEmail() != null) emailTargets.add(se.getStudent().getEmail());
                }
            } else if (req.recipientUserId() != null) {
                boolean enrolled = studentEventRepository.existsByStudentUserIdAndEventIdAndStatusIn(
                        req.recipientUserId(), event.getId(), List.of(RegistrationStatus.PENDING,
                                 RegistrationStatus.CONFIRMED));
                if (!enrolled) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Recipient outside event");
                recipientUser = userRepository.findById(req.recipientUserId())
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Recipient user not found"));
                emailTargets.add(recipientUser.getEmail());
            } else {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Provide registrationId or recipientUserId when messaging a student");
            }
        } else if (scope == RecipientScope.EVENT_STUDENTS) {
            List<StudentEvent> activeLinks = studentEventRepository.findByEventIdOrderByCreatedAtDesc(event.getId()).stream()
                    .filter(se -> se.getStatus().consumesSlot())
                    .toList();
            for (StudentEvent se : activeLinks) {
                if (se.getStudent().getEmail() != null) emailTargets.add(se.getStudent().getEmail());
                if (se.getStudent().getUser() != null) {
                    saveNotification(se.getStudent().getUser(), "Message (" + event.getTitle() + ")", req.body().trim());
                }
            }
        } else if (scope == RecipientScope.ALL) {
            if (req.recipientUserId() != null) {
                recipientUser = userRepository.findById(req.recipientUserId())
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Recipient not found"));
                emailTargets.add(recipientUser.getEmail());
            } else {
                List<StudentEvent> activeLinks = studentEventRepository.findByEventIdOrderByCreatedAtDesc(event.getId()).stream()
                        .filter(se -> se.getStatus().consumesSlot())
                        .toList();
                for (StudentEvent se : activeLinks) {
                    if (se.getStudent().getEmail() != null) emailTargets.add(se.getStudent().getEmail());
                }
                if (event.getEventHead() != null) emailTargets.add(event.getEventHead().getEmail());
            }
        }

        if (recipientUser != null) {
            saveNotification(recipientUser,
                    req.subject() != null && !req.subject().isBlank() ? req.subject().trim() : "Message: " + event.getTitle(),
                    req.body().trim());
        }

        boolean sendEmail = Boolean.TRUE.equals(req.sendEmail());
        Message msg = new Message();
        msg.setEvent(event);
        msg.setRegistration(registration);
        msg.setSender(sender);
        msg.setSenderRole(role);
        msg.setRecipient(recipientUser);
        msg.setRecipientScope(scope);
        msg.setSubject(req.subject() != null && !req.subject().isBlank() ? req.subject().trim() : event.getTitle());
        msg.setBody(req.body().trim());
        msg.setEmailRequested(sendEmail);
        msg = messageRepository.save(msg);

        if (sendEmail && !emailTargets.isEmpty()) {
            List<String> distinctEmails = emailTargets.stream().filter(Objects::nonNull).distinct().toList();
            String subj = msg.getSubject();
            String bodyText = msg.getBody();
            String evTitle = event.getTitle();
            emailService.trackDelivery(msg.getId(), distinctEmails.stream()
                    .<java.util.function.Supplier<java.util.concurrent.CompletableFuture<Boolean>>>map(to ->
                            () -> emailService.sendNotificationMessageEmail(to, subj, evTitle, senderDisplay, role, bodyText))
                    .toList());
        }

        return toMessageView(msg);
    }

    @Transactional(readOnly = true)
    public List<MessageDto.MessageView> listByRegistration(AuthenticatedUser principal, Long registrationId) {
        Registration reg = registrationRepository.findWithDetailsById(registrationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Registration not found"));
        eventAccessGuard.assertCanAccessEvent(principal, reg.getEvent().getId());
        return messageRepository.findByRegistrationIdOrderByCreatedAtAsc(registrationId).stream()
                .map(MessagingService::toMessageView)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<MessageDto.MessageView> listByEvent(AuthenticatedUser principal, Long eventId) {
        if ("STUDENT".equals(principal.role())) {
            Student student = studentAccessGuard.requireStudent(principal);
            studentAccessGuard.assertEventConfirmed(student, eventId);
            return messageRepository.findEventMessagesForParticipant(eventId, principal.userId()).stream()
                    .map(MessagingService::toMessageView)
                    .toList();
        }
        eventAccessGuard.assertCanAccessEvent(principal, eventId);
        return messageRepository.findByEventIdOrderByCreatedAtDesc(eventId).stream()
                .map(MessagingService::toMessageView)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<MessageDto.MessageView> listAllForAdmin() {
        return messageRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(MessagingService::toMessageView)
                .toList();
    }

    private void saveNotification(User user, String title, String body) {
        Notification n = new Notification();
        n.setUser(user);
        n.setTitle(title);
        n.setMessage(body);
        notificationRepository.save(n);
        publisher.publishEvent(new PushService.MessageNotice(user.getId()));
    }

    public static MessageDto.MessageView toMessageView(Message m) {
        return new MessageDto.MessageView(
                m.getId(),
                m.getEvent().getId(),
                m.getEvent().getTitle(),
                m.getRegistration() != null ? m.getRegistration().getId() : null,
                m.getRegistration() != null ? m.getRegistration().getRegistrationCode() : null,
                m.getSender().getId(),
                m.getSender().getUsername(),
                m.getSender().getFullName() != null ? m.getSender().getFullName() : m.getSender().getUsername(),
                m.getSenderRole(),
                m.getRecipient() != null ? m.getRecipient().getId() : null,
                m.getRecipient() != null ? m.getRecipient().getUsername() : null,
                m.getRecipientScope(),
                m.getSubject(),
                m.getBody(),
                m.isSentViaEmail(),
                m.getCreatedAt()
        );
    }
}
