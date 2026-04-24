-- Plan C.9 / #777: play-by-play log for live games.
-- Immutable append-only entries; correction flow (C.11) writes reversal
-- rows rather than mutating history. play_type is a VARCHAR for enum
-- flexibility — the code-side PlayType enum is the allowlist.

CREATE TABLE IF NOT EXISTS game_play (
    id BIGSERIAL PRIMARY KEY,
    game_id BIGINT NOT NULL REFERENCES games(id),
    period INT NOT NULL,
    clock_seconds INT NOT NULL,
    team_id BIGINT NOT NULL REFERENCES teams(id),
    play_type VARCHAR(40) NOT NULL,
    description VARCHAR(255),
    home_score_after INT NOT NULL,
    away_score_after INT NOT NULL,
    created_by_user_id BIGINT NOT NULL REFERENCES users(id),
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    CONSTRAINT game_play_period_chk CHECK (period >= 1 AND period <= 9),
    CONSTRAINT game_play_clock_chk CHECK (clock_seconds >= 0 AND clock_seconds <= 7200),
    CONSTRAINT game_play_scores_chk CHECK (home_score_after >= 0 AND away_score_after >= 0)
);

CREATE INDEX IF NOT EXISTS idx_game_play_game_id ON game_play(game_id);
CREATE INDEX IF NOT EXISTS idx_game_play_team_id ON game_play(team_id);
CREATE INDEX IF NOT EXISTS idx_game_play_created_by ON game_play(created_by_user_id);
CREATE INDEX IF NOT EXISTS idx_game_play_game_created ON game_play(game_id, created_at);
