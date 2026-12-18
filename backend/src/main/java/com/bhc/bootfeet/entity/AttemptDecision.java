package com.bhc.bootfeet.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name="attempt_decisions")
public class AttemptDecision {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
    @ManyToOne(optional=false) @JoinColumn(name="attempt_id") public Attempt attempt;
    @ManyToOne @JoinColumn(name="destination_id") public ExamTest destination;
    @Column(name="actor_id") public Long actorId;
    @Column(length=24) public String decision;
    @Column(length=1500) public String explanation;
    @Column(name="decided_at") public LocalDateTime decidedAt = LocalDateTime.now();
    // A non-null key reserves one seat for this student and event until used or released.
    @Column(name="reservation_key", unique=true, length=64) public String reservationKey;
    @OneToOne @JoinColumn(name="replacement_id") public Attempt replacement;
}
