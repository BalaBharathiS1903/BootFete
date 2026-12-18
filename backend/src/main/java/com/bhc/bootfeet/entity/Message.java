package com.bhc.bootfeet.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "messages")
@org.hibernate.annotations.SQLRestriction("archived = false")
public class Message {
    @Column(nullable=false)
    private boolean archived;
    public void archive() { archived = true; }


    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_id", nullable = false)
    private Event event;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "registration_id")
    private Registration registration;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sender_user_id", nullable = false)
    private User sender;

    @Column(name = "sender_role", nullable = false, length = 30)
    private String senderRole;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recipient_user_id")
    private User recipient;

    @Enumerated(EnumType.STRING)
    @Column(name = "recipient_scope", nullable = false, length = 30)
    private RecipientScope recipientScope;

    @Column(length = 200)
    private String subject;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String body;

    @Column(name = "sent_via_email", nullable = false)
    private boolean sentViaEmail = false;

    @Column(name = "email_requested", nullable = false)
    private boolean emailRequested;

    public void setEmailRequested(boolean requested) { this.emailRequested = requested; }
    public boolean isEmailRequested() { return emailRequested; }

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Event getEvent() { return event; }
    public void setEvent(Event event) { this.event = event; }

    public Registration getRegistration() { return registration; }
    public void setRegistration(Registration registration) { this.registration = registration; }

    public User getSender() { return sender; }
    public void setSender(User sender) { this.sender = sender; }

    public String getSenderRole() { return senderRole; }
    public void setSenderRole(String senderRole) { this.senderRole = senderRole; }

    public User getRecipient() { return recipient; }
    public void setRecipient(User recipient) { this.recipient = recipient; }

    public RecipientScope getRecipientScope() { return recipientScope; }
    public void setRecipientScope(RecipientScope recipientScope) { this.recipientScope = recipientScope; }

    public String getSubject() { return subject; }
    public void setSubject(String subject) { this.subject = subject; }

    public String getBody() { return body; }
    public void setBody(String body) { this.body = body; }

    public boolean isSentViaEmail() { return sentViaEmail; }
    public void setSentViaEmail(boolean sentViaEmail) { this.sentViaEmail = sentViaEmail; }

    public LocalDateTime getCreatedAt() { return createdAt; }
}
