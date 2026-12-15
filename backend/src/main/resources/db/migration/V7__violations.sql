CREATE TABLE IF NOT EXISTS violations (
    id BIGINT NOT NULL AUTO_INCREMENT,
    attempt_id BIGINT NOT NULL,
    violation_type VARCHAR(40) NOT NULL,
    details VARCHAR(255),
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    KEY idx_viol_attempt_time (attempt_id, created_at),
    CONSTRAINT fk_viol_attempt FOREIGN KEY (attempt_id) REFERENCES attempts (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
