-- Plan C.11 / #805: immutable audit trail of staff score corrections.
--
-- A correction does NOT mutate prior game_play rows (those remain the
-- historical record of what the scoreboard showed). Instead it:
--   1. Writes a row here with the previous/new scores, the reason, and
--      a reference to the play being reversed (nullable — a correction
--      may adjust the running total without pinning to a single play).
--   2. Updates the game's current home/away score.
--   3. Appends a reversal row to game_play via PlayByPlayService (C.9),
--      so replaying game_play still reconstructs the scoreboard exactly.
--
-- Idempotency is scoped per (corrected_by_user_id, idempotency_key) so
-- two staff on the same game cannot collide on common keys; the unique
-- constraint lets us treat a same-key replay as "return existing row".

CREATE TABLE IF NOT EXISTS game_score_correction (
    id BIGSERIAL PRIMARY KEY,
    game_id BIGINT NOT NULL REFERENCES games(id) ON DELETE CASCADE,
    play_id BIGINT REFERENCES game_play(id),
    previous_home_score INT NOT NULL,
    previous_away_score INT NOT NULL,
    new_home_score INT NOT NULL,
    new_away_score INT NOT NULL,
    reason VARCHAR(500) NOT NULL,
    corrected_by_user_id BIGINT NOT NULL REFERENCES users(id),
    idempotency_key VARCHAR(100) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    CONSTRAINT game_score_correction_scores_chk CHECK (
        previous_home_score >= 0 AND previous_away_score >= 0
        AND new_home_score >= 0 AND new_away_score >= 0
    ),
    CONSTRAINT game_score_correction_reason_chk CHECK (char_length(btrim(reason)) > 0),
    CONSTRAINT game_score_correction_idem_uq UNIQUE (corrected_by_user_id, idempotency_key)
);

CREATE INDEX IF NOT EXISTS idx_game_score_correction_game
    ON game_score_correction(game_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_game_score_correction_user
    ON game_score_correction(corrected_by_user_id);
