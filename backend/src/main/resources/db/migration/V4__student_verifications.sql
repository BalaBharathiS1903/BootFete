CREATE TABLE IF NOT EXISTS student_verifications (
    id BIGINT NOT NULL AUTO_INCREMENT,
    registration_id BIGINT NOT NULL,
    event_id BIGINT NOT NULL,
    student_id BIGINT NOT NULL,
    team_lead_id BIGINT,
    team_lead_status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    team_lead_notes TEXT,
    admin_status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    admin_notes TEXT,
    verified_at DATETIME(6),
    approved_at DATETIME(6),
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_sv_reg_event (registration_id, event_id),
    KEY idx_sv_event_status (event_id, team_lead_status, admin_status),
    KEY idx_sv_student (student_id),
    CONSTRAINT fk_sv_registration FOREIGN KEY (registration_id) REFERENCES registrations (id) ON DELETE CASCADE,
    CONSTRAINT fk_sv_event FOREIGN KEY (event_id) REFERENCES events (id) ON DELETE CASCADE,
    CONSTRAINT fk_sv_student FOREIGN KEY (student_id) REFERENCES students (id) ON DELETE CASCADE,
    CONSTRAINT fk_sv_team_lead FOREIGN KEY (team_lead_id) REFERENCES team_leads (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS approval_messages (
    id BIGINT NOT NULL AUTO_INCREMENT,
    verification_id BIGINT NOT NULL,
    sender_user_id BIGINT NOT NULL,
    sender_role VARCHAR(30) NOT NULL,
    message TEXT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    KEY idx_am_verification (verification_id, created_at),
    CONSTRAINT fk_am_verification FOREIGN KEY (verification_id) REFERENCES student_verifications (id) ON DELETE CASCADE,
    CONSTRAINT fk_am_sender FOREIGN KEY (sender_user_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
