CREATE TABLE form_delivery_receipts (
    delivery_id VARCHAR(128) NOT NULL,
    event_id BIGINT NOT NULL,
    payload_hash CHAR(64) NOT NULL,
    received_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (delivery_id, event_id)
);
