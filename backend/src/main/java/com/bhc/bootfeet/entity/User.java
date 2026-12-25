package com.bhc.bootfeet.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 80)
    private String username;

    @Column(nullable = false, unique = true, length = 150)
    private String email;

    @com.fasterxml.jackson.annotation.JsonIgnore
    @Column(name="otp_hash")
    private String otpHash;
    private LocalDateTime otpExpires;
    private LocalDateTime otpRequested;
    private int otpErrors;
    private LocalDateTime otpLockedUntil;

    public boolean locked(LocalDateTime now) {
        return otpLockedUntil != null && now.isBefore(otpLockedUntil);
    }
    public boolean expired(LocalDateTime now) {
        return otpExpires != null && !otpExpires.isAfter(now);
    }
    private LocalDateTime loginMailAt;
    private String loginMailState;

    public LocalDateTime getLoginMailAt() { return loginMailAt; }
    public String getLoginMailState() {
        if ("Sending".equals(loginMailState) && otpRequested != null && otpRequested.plusMinutes(2).isBefore(LocalDateTime.now()))
            return "Failed";
        return loginMailState;
    }
    public boolean canRequest(LocalDateTime now) {
        return !locked(now) && (otpRequested == null || !otpRequested.plusSeconds(30).isAfter(now));
    }
    public void issue(String hash, LocalDateTime now, int minutes) {
        if (!canRequest(now)) throw new IllegalStateException("Code not available");
        if (otpLockedUntil != null || otpRequested == null || !otpRequested.plusMinutes(15).isAfter(now)) {
            otpErrors = 0;
            otpLockedUntil = null;
        }
        otpRequested = now;
        otpExpires = now.plusMinutes(minutes);
        otpHash = hash;
        loginMailState = "Sending";
    }
    public void delivered(String hash, boolean sent) {
        if (!java.util.Objects.equals(hash, otpHash)) return;
        loginMailState = sent ? "Sent" : "Failed";
        if (sent) loginMailAt = LocalDateTime.now();
        else clearCode();
    }
    public String validHash() {
        return otpExpires != null && otpExpires.isAfter(LocalDateTime.now()) && otpErrors < 5 ? otpHash : null;
    }
    public void failedAttempt() {
        if (++otpErrors >= 5) {
            otpLockedUntil = LocalDateTime.now().plusMinutes(15);
            clearCode();
        }
    }
    public void consumeCode() { clearCode(); otpErrors = 0; }
    public void clearCode() { otpHash = null; otpExpires = null; }


    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "role_id")
    private Role role;

    @Column(name = "full_name", length = 120)
    private String fullName;

    @Column(length = 25)
    private String phone;

    @Column(length = 100)
    private String department;

    @Column(name = "staff_code", length = 40)
    private String staffCode;

    @Column(nullable = false)
    private boolean active = true;



    @Column(name = "token_version", nullable = false)
    private int tokenVersion = 0;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.email != null) this.email = this.email.trim().toLowerCase();
        if (this.username != null) this.username = this.username.trim().toLowerCase();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
        if (this.email != null) this.email = this.email.trim().toLowerCase();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getEmail() { return email; }
    public void setEmail(String email) { if (!java.util.Objects.equals(this.email,email)) clearCode(); this.email = email; }


    public Role getRole() { return role; }
    public void setRole(Role role) { this.role = role; }

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getDepartment() { return department; }
    public void setDepartment(String department) { this.department = department; }

    public String getStaffCode() { return staffCode; }
    public void setStaffCode(String staffCode) { this.staffCode = staffCode; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; if (!active) clearCode(); }



    public int getTokenVersion() { return tokenVersion; }
    public void setTokenVersion(int tokenVersion) { this.tokenVersion = tokenVersion; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
}
