-- V97: QR secret rotation state + per-token soft-revocation (issue #795 H.2).
--
-- Extends the V96 check-in machinery:
--   * player_event_qr gains revoked_at / revoked_by / revoked_reason so staff
--     can invalidate an individual QR without waiting for natural expiry.
--   * qr_signing_secret tracks the signing material used to HMAC tokens. At
--     most one row is ACTIVE; DEPRECATED rows stay verifiable during a grace
--     period so in-flight tokens keep working past a rotation; REVOKED rows
--     are historical.

ALTER TABLE player_event_qr
    ADD COLUMN IF NOT EXISTS revoked_at TIMESTAMP NULL,
    ADD COLUMN IF NOT EXISTS revoked_by BIGINT NULL REFERENCES "user"(id),
    ADD COLUMN IF NOT EXISTS revoked_reason VARCHAR(128) NULL;

CREATE INDEX IF NOT EXISTS idx_player_event_qr_revoked_at
    ON player_event_qr(revoked_at) WHERE revoked_at IS NULL;

CREATE TABLE IF NOT EXISTS qr_signing_secret (
    id BIGSERIAL PRIMARY KEY,
    label VARCHAR(64) NOT NULL UNIQUE,
    secret_value VARCHAR(512) NOT NULL,
    status VARCHAR(32) NOT NULL,
    activated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deprecated_at TIMESTAMP NULL,
    rotated_by BIGINT NULL REFERENCES "user"(id),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Enforce at most one ACTIVE secret.
CREATE UNIQUE INDEX IF NOT EXISTS idx_qr_signing_secret_one_active
    ON qr_signing_secret(status) WHERE status = 'ACTIVE';

CREATE INDEX IF NOT EXISTS idx_qr_signing_secret_label
    ON qr_signing_secret(label);
