CREATE TABLE committees (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(120) NOT NULL UNIQUE,
    description TEXT NOT NULL,
    responsibilities TEXT NOT NULL,
    head_id BIGINT,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    version BIGINT NOT NULL DEFAULT 0,
    FOREIGN KEY (head_id) REFERENCES users(id)
);
CREATE TABLE committee_members (
    committee_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    PRIMARY KEY (committee_id,user_id),
    FOREIGN KEY (committee_id) REFERENCES committees(id),
    FOREIGN KEY (user_id) REFERENCES users(id)
);
CREATE INDEX idx_committee_user ON committee_members(user_id);
CREATE INDEX idx_role_history ON audit_logs(action, created_at);
INSERT INTO roles(name) VALUES ('UNASSIGNED');
