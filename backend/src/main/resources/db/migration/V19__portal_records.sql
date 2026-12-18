ALTER TABLE messages ADD COLUMN archived BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE students ADD COLUMN archived BOOLEAN NOT NULL DEFAULT FALSE;
CREATE INDEX idx_retest_queue ON attempts(status,id);
CREATE INDEX idx_entry_queue ON registrations(event_id,status,created_at);
