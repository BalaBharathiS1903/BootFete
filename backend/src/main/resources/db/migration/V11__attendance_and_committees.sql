-- BOOTFETE v2.1: Attendance Check-In tracking for Event Leads / Admin
ALTER TABLE student_event ADD COLUMN checked_in BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE student_event ADD COLUMN checked_in_at DATETIME(6) NULL;
ALTER TABLE student_event ADD COLUMN checked_in_by_user_id BIGINT NULL;
ALTER TABLE student_event ADD CONSTRAINT fk_se_checked_in_by FOREIGN KEY (checked_in_by_user_id) REFERENCES users (id) ON DELETE SET NULL;
CREATE INDEX idx_se_checked_in ON student_event (event_id, checked_in);
