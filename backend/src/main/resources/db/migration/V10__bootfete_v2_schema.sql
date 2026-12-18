-- BOOTFETE v2.0 Schema Upgrade:
-- Removes all payment structures; introduces venues, rounds, teams, team_members,
-- student_event, registration_conflicts, messages, roles (EVENT_LEAD, STAFF_COORDINATOR),
-- admin override audit columns, and HackerRank-style coding/text question support.

-- 1. Roles & Users extensions
INSERT IGNORE INTO roles (name) VALUES ('EVENT_LEAD'), ('STAFF_COORDINATOR');

ALTER TABLE users ADD COLUMN full_name VARCHAR(120) NULL;
ALTER TABLE users ADD COLUMN phone VARCHAR(25) NULL;
ALTER TABLE users ADD COLUMN department VARCHAR(100) NULL;
ALTER TABLE users ADD COLUMN staff_code VARCHAR(40) NULL;
ALTER TABLE users ADD COLUMN token_version INT NOT NULL DEFAULT 0;

-- Drop redundant legacy tables
DROP TABLE IF EXISTS approval_messages;
DROP TABLE IF EXISTS student_verifications;
DROP TABLE IF EXISTS registration_events;
DROP TABLE IF EXISTS registrations;
DROP TABLE IF EXISTS team_lead_events;
DROP TABLE IF EXISTS team_leads;
DROP TABLE IF EXISTS admins;

-- 2. Venues
CREATE TABLE IF NOT EXISTS venues (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(150) NOT NULL,
    building VARCHAR(120),
    capacity INT NOT NULL DEFAULT 60,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_venues_name (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 3. Events: remove fee & single-slot columns; add INDIVIDUAL/TEAM + 1-to-1 Event Lead & Staff Coordinator
ALTER TABLE events DROP COLUMN fee;
ALTER TABLE events DROP COLUMN event_date;
ALTER TABLE events DROP COLUMN event_time;
ALTER TABLE events DROP COLUMN venue;
ALTER TABLE events DROP COLUMN coordinator_name;
ALTER TABLE events DROP COLUMN coordinator_phone;

ALTER TABLE events ADD COLUMN event_type VARCHAR(20) NOT NULL DEFAULT 'INDIVIDUAL';
ALTER TABLE events ADD COLUMN min_team_size INT NOT NULL DEFAULT 1;
ALTER TABLE events ADD COLUMN max_team_size INT NOT NULL DEFAULT 1;
ALTER TABLE events ADD COLUMN event_lead_user_id BIGINT NULL;
ALTER TABLE events ADD COLUMN staff_coordinator_user_id BIGINT NULL;

ALTER TABLE events ADD CONSTRAINT uk_events_event_lead UNIQUE (event_lead_user_id);
ALTER TABLE events ADD CONSTRAINT uk_events_staff_coord UNIQUE (staff_coordinator_user_id);
ALTER TABLE events ADD CONSTRAINT fk_events_event_lead FOREIGN KEY (event_lead_user_id) REFERENCES users (id) ON DELETE SET NULL;
ALTER TABLE events ADD CONSTRAINT fk_events_staff_coord FOREIGN KEY (staff_coordinator_user_id) REFERENCES users (id) ON DELETE SET NULL;

-- 4. Rounds (PRELIMS, FINALS per event with date, start_time, end_time, venue)
CREATE TABLE IF NOT EXISTS rounds (
    id BIGINT NOT NULL AUTO_INCREMENT,
    event_id BIGINT NOT NULL,
    round_type VARCHAR(20) NOT NULL,
    round_date DATE NOT NULL,
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    venue_id BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_rounds_event_type (event_id, round_type),
    KEY idx_rounds_venue_date (venue_id, round_date, start_time, end_time),
    CONSTRAINT fk_rounds_event FOREIGN KEY (event_id) REFERENCES events (id) ON DELETE CASCADE,
    CONSTRAINT fk_rounds_venue FOREIGN KEY (venue_id) REFERENCES venues (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 5. Students unique email key
ALTER TABLE students ADD CONSTRAINT uk_students_email UNIQUE (email);

-- 6. Teams & Team Members
CREATE TABLE IF NOT EXISTS teams (
    id BIGINT NOT NULL AUTO_INCREMENT,
    team_code VARCHAR(40) NOT NULL,
    access_token VARCHAR(64) NOT NULL,
    team_name VARCHAR(150) NOT NULL,
    leader_student_id BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_teams_code (team_code),
    UNIQUE KEY uk_teams_token (access_token),
    CONSTRAINT fk_teams_leader FOREIGN KEY (leader_student_id) REFERENCES students (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS team_members (
    id BIGINT NOT NULL AUTO_INCREMENT,
    team_id BIGINT NOT NULL,
    student_id BIGINT NOT NULL,
    is_leader BOOLEAN NOT NULL DEFAULT FALSE,
    joined_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_team_member (team_id, student_id),
    CONSTRAINT fk_tm_team FOREIGN KEY (team_id) REFERENCES teams (id) ON DELETE CASCADE,
    CONSTRAINT fk_tm_student FOREIGN KEY (student_id) REFERENCES students (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 7. Registrations (NO payment fields; PENDING -> SENT_TO_COORDINATOR -> CONFIRMED / REJECTED / CANCELLED)
CREATE TABLE IF NOT EXISTS registrations (
    id BIGINT NOT NULL AUTO_INCREMENT,
    registration_code VARCHAR(40) NOT NULL,
    event_id BIGINT NOT NULL,
    student_id BIGINT NOT NULL,
    team_id BIGINT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    source VARCHAR(30) NOT NULL DEFAULT 'WEBSITE',
    notes TEXT NULL,
    rejection_reason VARCHAR(500) NULL,
    notify_student BOOLEAN NOT NULL DEFAULT TRUE,
    override_by_user_id BIGINT NULL,
    override_reason TEXT NULL,
    email_sent BOOLEAN NOT NULL DEFAULT FALSE,
    sent_to_coordinator_at DATETIME(6) NULL,
    confirmed_at DATETIME(6) NULL,
    cancelled_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_registrations_code (registration_code),
    KEY idx_reg_event_status (event_id, status),
    KEY idx_reg_student_status (student_id, status),
    KEY idx_reg_team (team_id),
    KEY idx_reg_status (status),
    CONSTRAINT fk_reg_event FOREIGN KEY (event_id) REFERENCES events (id) ON DELETE CASCADE,
    CONSTRAINT fk_reg_student FOREIGN KEY (student_id) REFERENCES students (id) ON DELETE CASCADE,
    CONSTRAINT fk_reg_team FOREIGN KEY (team_id) REFERENCES teams (id) ON DELETE SET NULL,
    CONSTRAINT fk_reg_override_by FOREIGN KEY (override_by_user_id) REFERENCES users (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 8. student_event: one row per student per event (including each team member)
CREATE TABLE IF NOT EXISTS student_event (
    id BIGINT NOT NULL AUTO_INCREMENT,
    student_id BIGINT NOT NULL,
    event_id BIGINT NOT NULL,
    registration_id BIGINT NOT NULL,
    team_id BIGINT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    qualified BOOLEAN NOT NULL DEFAULT FALSE,
    qualified_at DATETIME(6) NULL,
    qualified_by_user_id BIGINT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_student_event (student_id, event_id),
    KEY idx_se_student_status (student_id, status),
    KEY idx_se_event_status (event_id, status),
    KEY idx_se_team (team_id),
    CONSTRAINT fk_se_student FOREIGN KEY (student_id) REFERENCES students (id) ON DELETE CASCADE,
    CONSTRAINT fk_se_event FOREIGN KEY (event_id) REFERENCES events (id) ON DELETE CASCADE,
    CONSTRAINT fk_se_registration FOREIGN KEY (registration_id) REFERENCES registrations (id) ON DELETE CASCADE,
    CONSTRAINT fk_se_team FOREIGN KEY (team_id) REFERENCES teams (id) ON DELETE SET NULL,
    CONSTRAINT fk_se_qualified_by FOREIGN KEY (qualified_by_user_id) REFERENCES users (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 9. Google Form / CSV Import Conflicts List
CREATE TABLE IF NOT EXISTS registration_conflicts (
    id BIGINT NOT NULL AUTO_INCREMENT,
    event_id BIGINT NULL,
    event_title_raw VARCHAR(200),
    source VARCHAR(30) NOT NULL DEFAULT 'GOOGLE_FORM',
    student_name VARCHAR(120),
    register_no VARCHAR(40),
    email VARCHAR(150),
    phone VARCHAR(25),
    department VARCHAR(100),
    college VARCHAR(180),
    `year` VARCHAR(20),
    team_name VARCHAR(150),
    members_json TEXT,
    conflict_reason TEXT NOT NULL,
    raw_payload TEXT,
    status VARCHAR(20) NOT NULL DEFAULT 'OPEN',
    resolved_by_user_id BIGINT NULL,
    resolved_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    KEY idx_rc_event_status (event_id, status),
    CONSTRAINT fk_rc_event FOREIGN KEY (event_id) REFERENCES events (id) ON DELETE SET NULL,
    CONSTRAINT fk_rc_resolved_by FOREIGN KEY (resolved_by_user_id) REFERENCES users (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 10. Messaging (per registration or event, with timestamps)
CREATE TABLE IF NOT EXISTS messages (
    id BIGINT NOT NULL AUTO_INCREMENT,
    event_id BIGINT NOT NULL,
    registration_id BIGINT NULL,
    sender_user_id BIGINT NOT NULL,
    sender_role VARCHAR(30) NOT NULL,
    recipient_user_id BIGINT NULL,
    recipient_scope VARCHAR(30) NOT NULL,
    subject VARCHAR(200),
    body TEXT NOT NULL,
    sent_via_email BOOLEAN NOT NULL DEFAULT FALSE,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    KEY idx_msg_event (event_id, created_at),
    KEY idx_msg_reg (registration_id, created_at),
    KEY idx_msg_recipient (recipient_user_id, created_at),
    CONSTRAINT fk_msg_event FOREIGN KEY (event_id) REFERENCES events (id) ON DELETE CASCADE,
    CONSTRAINT fk_msg_registration FOREIGN KEY (registration_id) REFERENCES registrations (id) ON DELETE CASCADE,
    CONSTRAINT fk_msg_sender FOREIGN KEY (sender_user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_msg_recipient FOREIGN KEY (recipient_user_id) REFERENCES users (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 11. Audit Log Enhancements
ALTER TABLE audit_logs ADD COLUMN override_flag BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE audit_logs ADD COLUMN reason TEXT NULL;

-- 12. Online Test Module Enhancements (HackerRank coding/text + MCQ, concurrency, indexes)
ALTER TABLE questions MODIFY COLUMN correct_option VARCHAR(5) NULL;
ALTER TABLE questions ADD COLUMN starter_code TEXT NULL;
ALTER TABLE questions ADD COLUMN expected_output TEXT NULL;

ALTER TABLE answers ADD COLUMN answer_text TEXT NULL;

ALTER TABLE attempts ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE attempts ADD COLUMN last_violation_at DATETIME(6) NULL;

ALTER TABLE tests ADD CONSTRAINT fk_tests_ended_by FOREIGN KEY (ended_by_user_id) REFERENCES users (id) ON DELETE SET NULL;
CREATE INDEX idx_tests_status ON tests (status);
CREATE INDEX idx_qb_status ON question_banks (status);
