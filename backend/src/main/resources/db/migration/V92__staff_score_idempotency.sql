-- Idempotency record for staff score submissions (plan C.2, issue #739).
--
-- The staff scoring portal posts partial score updates that are safe to
-- replay — but a double-tap from a referee's tablet should not apply the
-- score twice, and a conflict between two referees using the same key
-- with different bodies should surface loudly rather than silently
-- overwrite. The (user_id, key) composite PK scopes keys per staff user
-- so different referees cannot collide on common values.
--
-- request_hash is a SHA-256 of the canonicalized request body. On replay
-- with a matching hash we return the stored game state without applying;
-- a mismatching hash is a 409.
--
-- Records are self-expiring via expires_at; a cleanup job (or periodic
-- sweep) deletes rows past expiry. No cascade back into games — we only
-- care about preventing replays, not reconstructing them.

CREATE TABLE staff_score_idempotency (
    user_id       BIGINT       NOT NULL,
    key           VARCHAR(100) NOT NULL,
    game_id       BIGINT       NOT NULL REFERENCES games(id) ON DELETE CASCADE,
    request_hash  VARCHAR(64)  NOT NULL,
    created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at    TIMESTAMP    NOT NULL,
    PRIMARY KEY (user_id, key)
);

CREATE INDEX idx_staff_score_idempotency_expires
    ON staff_score_idempotency(expires_at);

CREATE INDEX idx_staff_score_idempotency_game
    ON staff_score_idempotency(game_id);
