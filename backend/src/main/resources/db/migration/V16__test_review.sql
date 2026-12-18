ALTER TABLE tests ADD COLUMN capacity INT NULL;
ALTER TABLE attempts ADD COLUMN review_status VARCHAR(24) NULL;
UPDATE attempts SET review_status='PENDING' WHERE status='DISQUALIFIED';

CREATE TABLE attempt_decisions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    attempt_id BIGINT NOT NULL,
    destination_id BIGINT,
    actor_id BIGINT NOT NULL,
    decision VARCHAR(24) NOT NULL,
    explanation VARCHAR(1500) NOT NULL,
    decided_at DATETIME(6) NOT NULL,
    reservation_key VARCHAR(64) UNIQUE,
    replacement_id BIGINT UNIQUE,
    FOREIGN KEY (attempt_id) REFERENCES attempts(id),
    FOREIGN KEY (destination_id) REFERENCES tests(id),
    FOREIGN KEY (actor_id) REFERENCES users(id),
    FOREIGN KEY (replacement_id) REFERENCES attempts(id)
);
CREATE INDEX idx_decision_attempt ON attempt_decisions(attempt_id,decided_at);
CREATE INDEX idx_decision_capacity ON attempt_decisions(destination_id,reservation_key);
