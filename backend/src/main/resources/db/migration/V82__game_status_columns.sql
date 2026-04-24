-- Tournament v2 foundation: extend the `games` table with the columns needed by
-- the live-scoring, standings, and brackets subsystems, plus an append-only
-- audit table for game status transitions.
--
-- Covers issue #724 (plan A.2). Additive only — every new column has a safe
-- default or is nullable so existing rows are untouched.
--
-- `games.status` already exists as a free-form text column (default 'scheduled').
-- This migration does NOT convert it to an enum to avoid breaking writes that
-- still use the lowercase value; the lifecycle state machine (A.6) will
-- normalize values in a follow-up migration before adding a CHECK constraint.

ALTER TABLE games
    ADD COLUMN IF NOT EXISTS period          INTEGER,
    ADD COLUMN IF NOT EXISTS clock_seconds   INTEGER,
    ADD COLUMN IF NOT EXISTS last_scored_at  TIMESTAMP,
    ADD COLUMN IF NOT EXISTS last_updated_at TIMESTAMP,
    ADD COLUMN IF NOT EXISTS round_label     VARCHAR(64),
    ADD COLUMN IF NOT EXISTS game_number     INTEGER,
    ADD COLUMN IF NOT EXISTS notes           TEXT,
    ADD COLUMN IF NOT EXISTS is_forfeit      BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS forfeit_team_id BIGINT;

-- Lightweight FK so a forfeited game still references the losing team.
ALTER TABLE games
    ADD CONSTRAINT fk_games_forfeit_team
    FOREIGN KEY (forfeit_team_id) REFERENCES teams(id)
    DEFERRABLE INITIALLY DEFERRED;

CREATE INDEX IF NOT EXISTS idx_games_status        ON games(status);
CREATE INDEX IF NOT EXISTS idx_games_event_status  ON games(event_id, status);
CREATE INDEX IF NOT EXISTS idx_games_last_updated  ON games(last_updated_at);

-- Append-only audit of every status transition. The live-scoring portal
-- (Agent 4 / Group C) writes here on every state change so standings and
-- brackets can audit who moved a game to FINAL / FORFEIT / NO_CONTEST.
CREATE TABLE IF NOT EXISTS game_status_history (
    id              BIGSERIAL PRIMARY KEY,
    game_id         BIGINT NOT NULL REFERENCES games(id) ON DELETE CASCADE,
    from_status     VARCHAR(32),
    to_status       VARCHAR(32) NOT NULL,
    changed_by_user_id BIGINT REFERENCES users(id),
    reason          VARCHAR(255),
    created_at      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_game_status_history_game_id ON game_status_history(game_id);
CREATE INDEX IF NOT EXISTS idx_game_status_history_created_at ON game_status_history(created_at);
