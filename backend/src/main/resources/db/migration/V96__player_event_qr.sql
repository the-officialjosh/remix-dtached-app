-- V96: player_event_qr — signed QR codes for on-site check-in (issue #779 H.1).
--
-- Each row is one QR token bound to a single player_event_registration. The
-- token delivered to the player is {id, expires_at_epoch, HMAC-SHA256(id|exp)}
-- base64url-encoded; this table stores the id / issued / expires / redeemed
-- metadata so the server can atomically mark a check-in complete without ever
-- trusting the client-held token alone.

CREATE TABLE IF NOT EXISTS player_event_qr (
    id BIGSERIAL PRIMARY KEY,
    player_event_registration_id BIGINT NOT NULL
        REFERENCES player_event_registrations(id) ON DELETE CASCADE,
    issued_at TIMESTAMP NOT NULL DEFAULT NOW(),
    expires_at TIMESTAMP NOT NULL,
    redeemed_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    CONSTRAINT player_event_qr_unique_registration UNIQUE (player_event_registration_id)
);

CREATE INDEX IF NOT EXISTS idx_player_event_qr_registration
    ON player_event_qr(player_event_registration_id);

CREATE INDEX IF NOT EXISTS idx_player_event_qr_redeemed
    ON player_event_qr(redeemed_at) WHERE redeemed_at IS NOT NULL;
