CREATE TABLE IF NOT EXISTS question_banks (
    id BIGINT NOT NULL AUTO_INCREMENT,
    event_id BIGINT NOT NULL,
    created_by_user_id BIGINT NOT NULL,
    title VARCHAR(180) NOT NULL,
    description TEXT,
    status VARCHAR(30) NOT NULL DEFAULT 'DRAFT',
    admin_notes TEXT,
    locked BOOLEAN NOT NULL DEFAULT FALSE,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6),
    PRIMARY KEY (id),
    KEY idx_qb_event_status (event_id, status),
    CONSTRAINT fk_qb_event FOREIGN KEY (event_id) REFERENCES events (id) ON DELETE CASCADE,
    CONSTRAINT fk_qb_creator FOREIGN KEY (created_by_user_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS questions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    question_bank_id BIGINT NOT NULL,
    question_text TEXT NOT NULL,
    question_hash VARCHAR(64) NOT NULL,
    question_type VARCHAR(20) NOT NULL DEFAULT 'MCQ',
    difficulty VARCHAR(20) NOT NULL DEFAULT 'MEDIUM',
    marks INT NOT NULL DEFAULT 1,
    negative_marks INT NOT NULL DEFAULT 0,
    correct_option VARCHAR(5) NOT NULL,
    explanation TEXT,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_qb_hash (question_bank_id, question_hash),
    CONSTRAINT fk_q_bank FOREIGN KEY (question_bank_id) REFERENCES question_banks (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS options (
    id BIGINT NOT NULL AUTO_INCREMENT,
    question_id BIGINT NOT NULL,
    option_key VARCHAR(5) NOT NULL,
    option_text TEXT NOT NULL,
    PRIMARY KEY (id),
    KEY idx_opt_question (question_id),
    CONSTRAINT fk_opt_question FOREIGN KEY (question_id) REFERENCES questions (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS question_upload_history (
    id BIGINT NOT NULL AUTO_INCREMENT,
    question_bank_id BIGINT NOT NULL,
    uploaded_by_user_id BIGINT NOT NULL,
    file_name VARCHAR(200) NOT NULL,
    file_type VARCHAR(20) NOT NULL,
    total_rows INT NOT NULL DEFAULT 0,
    imported_rows INT NOT NULL DEFAULT 0,
    error_rows INT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_quh_bank FOREIGN KEY (question_bank_id) REFERENCES question_banks (id) ON DELETE CASCADE,
    CONSTRAINT fk_quh_user FOREIGN KEY (uploaded_by_user_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS question_approval_history (
    id BIGINT NOT NULL AUTO_INCREMENT,
    question_bank_id BIGINT NOT NULL,
    actor_user_id BIGINT NOT NULL,
    actor_role VARCHAR(30) NOT NULL,
    from_status VARCHAR(30),
    to_status VARCHAR(30) NOT NULL,
    remarks TEXT,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    KEY idx_qah_bank (question_bank_id, created_at),
    CONSTRAINT fk_qah_bank FOREIGN KEY (question_bank_id) REFERENCES question_banks (id) ON DELETE CASCADE,
    CONSTRAINT fk_qah_actor FOREIGN KEY (actor_user_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
