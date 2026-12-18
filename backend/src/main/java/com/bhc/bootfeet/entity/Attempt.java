package com.bhc.bootfeet.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "attempts")
public class Attempt {

    private LocalDateTime retestRequestedAt;
    private Long retestRequestedBy;
    @Column(length=1000)
    private String retestReason;

    public void requestRetest(Long actor,String reason) {
        retestRequestedAt=LocalDateTime.now();
        retestRequestedBy=actor;
        retestReason=reason;
    }
    public LocalDateTime getRetestRequestedAt() { return retestRequestedAt; }
    public String getRetestReason() { return retestReason; }

    @Column(name="review_status", length=24)
    private String reviewStatus;
    public String getReviewStatus() { return reviewStatus; }
    public void setReviewStatus(String value) { reviewStatus = value; }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "test_id", nullable = false)
    private ExamTest test;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private Student student;

    @Column(nullable = false, length = 30)
    private String status = "IN_PROGRESS";

    @Column(name = "started_at", nullable = false)
    private LocalDateTime startedAt;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;

    @Column(name = "violation_count", nullable = false)
    private int violationCount = 0;

    @Column(name = "last_violation_at")
    private LocalDateTime lastViolationAt;

    @Version
    @Column(nullable = false)
    private Long version = 0L;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public ExamTest getTest() { return test; }
    public void setTest(ExamTest test) { this.test = test; }

    public Student getStudent() { return student; }
    public void setStudent(Student student) { this.student = student; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public LocalDateTime getStartedAt() { return startedAt; }
    public void setStartedAt(LocalDateTime startedAt) { this.startedAt = startedAt; }

    public LocalDateTime getExpiresAt() { return expiresAt; }
    public void setExpiresAt(LocalDateTime expiresAt) { this.expiresAt = expiresAt; }

    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(LocalDateTime submittedAt) { this.submittedAt = submittedAt; }

    public int getViolationCount() { return violationCount; }
    public void setViolationCount(int violationCount) { this.violationCount = violationCount; }

    public LocalDateTime getLastViolationAt() { return lastViolationAt; }
    public void setLastViolationAt(LocalDateTime lastViolationAt) { this.lastViolationAt = lastViolationAt; }

    public Long getVersion() { return version; }
}
