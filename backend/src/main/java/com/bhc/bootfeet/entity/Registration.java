package com.bhc.bootfeet.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "registrations")
public class Registration {
    @Column(name = "department_shift", length = 10)
    private String departmentShift;
    public String getDepartmentShift() { return departmentShift; }
    public void setDepartmentShift(String value) { departmentShift = value; }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "registration_code", nullable = false, unique = true, length = 40)
    private String registrationCode;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_id", nullable = false)
    private Event event;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private Student student;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "team_id")
    private Team team;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private RegistrationStatus status = RegistrationStatus.PENDING;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private RegistrationSource source = RegistrationSource.WEBSITE;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(name = "rejection_reason", length = 500)
    private String rejectionReason;

    @Column(name = "notify_student", nullable = false)
    private boolean notifyStudent = true;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "override_by_user_id")
    private User overrideBy;

    @Column(name = "override_reason", columnDefinition = "TEXT")
    private String overrideReason;

    @Column(name = "email_sent", nullable = false)
    private boolean emailSent = false;


    @Column(name = "confirmed_at")
    private LocalDateTime confirmedAt;

    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "form_answers", columnDefinition = "TEXT")
    private String formAnswers;
    @Column(name = "prelims_score")
    private Integer prelimsScore;
    @Column(name = "finals_score")
    private Integer finalsScore;
    @Column(name = "winner_place")
    private Integer winnerPlace;

    public String getFormAnswers() { return formAnswers; }
    public void setFormAnswers(String value) { formAnswers = value; }
    public Integer getPrelimsScore() { return prelimsScore; }
    public Integer getFinalsScore() { return finalsScore; }
    public Integer getWinnerPlace() { return winnerPlace; }
    public void recordScores(Integer prelims, Integer finals, Integer place) {
        prelimsScore = prelims;
        finalsScore = finals;
        winnerPlace = place;
    }

    @Version
    @Column(nullable = false)
    private Long version = 0L;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getRegistrationCode() { return registrationCode; }
    public void setRegistrationCode(String registrationCode) { this.registrationCode = registrationCode; }

    public Event getEvent() { return event; }
    public void setEvent(Event event) { this.event = event; }

    public Student getStudent() { return student; }
    public void setStudent(Student student) { this.student = student; }

    public Team getTeam() { return team; }
    public void setTeam(Team team) { this.team = team; }

    public RegistrationStatus getStatus() { return status; }
    public void setStatus(RegistrationStatus status) { this.status = status; }

    public RegistrationSource getSource() { return source; }
    public void setSource(RegistrationSource source) { this.source = source; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }

    public String getRejectionReason() { return rejectionReason; }
    public void setRejectionReason(String rejectionReason) { this.rejectionReason = rejectionReason; }

    public boolean isNotifyStudent() { return notifyStudent; }
    public void setNotifyStudent(boolean notifyStudent) { this.notifyStudent = notifyStudent; }

    public User getOverrideBy() { return overrideBy; }
    public void setOverrideBy(User overrideBy) { this.overrideBy = overrideBy; }

    public String getOverrideReason() { return overrideReason; }
    public void setOverrideReason(String overrideReason) { this.overrideReason = overrideReason; }

    public boolean isEmailSent() { return emailSent; }
    public void setEmailSent(boolean emailSent) { this.emailSent = emailSent; }


    public LocalDateTime getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(LocalDateTime confirmedAt) { this.confirmedAt = confirmedAt; }

    public LocalDateTime getCancelledAt() { return cancelledAt; }
    public void setCancelledAt(LocalDateTime cancelledAt) { this.cancelledAt = cancelledAt; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public Long getVersion() { return version; }
}
