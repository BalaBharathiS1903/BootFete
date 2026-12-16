ALTER TABLE users ADD COLUMN token_version BIGINT NOT NULL DEFAULT 0;

ALTER TABLE tests ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE attempts ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE attempts ADD COLUMN active_guard VARCHAR(50) NULL;
ALTER TABLE answers ADD COLUMN version BIGINT NOT NULL DEFAULT 0;

UPDATE attempts a
SET active_guard = 'LIVE'
WHERE EXISTS (
    SELECT 1 FROM tests t WHERE t.id = a.test_id AND UPPER(t.test_mode) = 'LIVE'
);

UPDATE attempts a
SET active_guard = 'IN_PROGRESS'
WHERE a.active_guard IS NULL AND a.status = 'IN_PROGRESS';

ALTER TABLE attempts ADD CONSTRAINT uk_attempts_guard UNIQUE (test_id, student_id, active_guard);

CREATE INDEX idx_attempts_test_status ON attempts (test_id, status);
CREATE INDEX idx_registrations_status_created ON registrations (payment_status, created_at);
CREATE INDEX idx_registrations_utr ON registrations (utr_number);
CREATE INDEX idx_students_email ON students (email);
CREATE INDEX idx_tests_event_status ON tests (event_id, status);
