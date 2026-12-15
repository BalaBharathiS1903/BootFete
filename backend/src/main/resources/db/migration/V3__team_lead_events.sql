CREATE TABLE IF NOT EXISTS team_lead_events (
    id BIGINT NOT NULL AUTO_INCREMENT,
    team_lead_id BIGINT NOT NULL,
    event_id BIGINT NOT NULL,
    assigned_by BIGINT,
    assigned_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_team_lead_event (team_lead_id, event_id),
    KEY idx_tle_team_lead (team_lead_id),
    KEY idx_tle_event (event_id),
    CONSTRAINT fk_tle_team_lead FOREIGN KEY (team_lead_id) REFERENCES team_leads (id) ON DELETE CASCADE,
    CONSTRAINT fk_tle_event FOREIGN KEY (event_id) REFERENCES events (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
