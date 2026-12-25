CREATE TABLE form_delivery_keys (
    delivery_id VARCHAR(128) NOT NULL PRIMARY KEY,
    payload_hash CHAR(64) NOT NULL
);

-- Keep every historical receipt. An ambiguous key must never match a new SHA-256 digest.
INSERT INTO form_delivery_keys (delivery_id, payload_hash)
SELECT delivery_id, CASE WHEN COUNT(DISTINCT payload_hash) = 1 THEN MIN(payload_hash) ELSE 'ambiguous' END
FROM form_delivery_receipts
GROUP BY delivery_id;
