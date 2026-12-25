ALTER TABLE users ADD COLUMN otp_locked_until DATETIME(6);
CREATE TABLE otp_ip_limits (
    address VARCHAR(64) PRIMARY KEY,
    window_start DATETIME(6) NOT NULL,
    sends INT NOT NULL
);
CREATE INDEX idx_otp_window ON otp_ip_limits(window_start);
