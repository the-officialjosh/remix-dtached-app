-- Tournament v2 E.10 / E.11: manual awards (GAME_MVP, EVENT_MVP, etc.)
--
-- Awards are non-statistical recognition assigned by tournament staff. One
-- row per (event, type, player) — the partial unique index below enforces
-- "no duplicate award of the same type for the same player at the same event"
-- while still allowing soft-delete + reassignment.
--
-- award_type column holds the AwardType enum name (string). Display labels,
-- descriptions, and sport-format compatibility are defined in code as enum
-- metadata (E.11) so a fresh deploy is consistent without a separate seed step.
--
-- References issues #835, #851.

CREATE TABLE IF NOT EXISTS award (
    id              BIGSERIAL PRIMARY KEY,
    event_id        BIGINT       NOT NULL REFERENCES tournament_events(id) ON DELETE CASCADE,
    division_id     BIGINT       NULL     REFERENCES event_divisions(id)   ON DELETE SET NULL,
    game_id         BIGINT       NULL     REFERENCES games(id)             ON DELETE SET NULL,
    player_id       BIGINT       NOT NULL REFERENCES players(id)           ON DELETE CASCADE,
    team_id         BIGINT       NULL     REFERENCES teams(id)             ON DELETE SET NULL,
    award_type      VARCHAR(64)  NOT NULL,
    awarded_by      BIGINT       NULL     REFERENCES users(id)             ON DELETE SET NULL,
    awarded_at      TIMESTAMP    NOT NULL DEFAULT NOW(),
    notes           VARCHAR(512) NULL,
    created_at      TIMESTAMP    NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMP    NOT NULL DEFAULT NOW(),
    deleted_at      TIMESTAMP    NULL
);

-- One award of a given type per player per event (active rows only — soft-
-- deletes don't block reassigning the same type).
CREATE UNIQUE INDEX IF NOT EXISTS uq_award_event_type_player_active
    ON award(event_id, award_type, player_id) WHERE deleted_at IS NULL;

CREATE INDEX IF NOT EXISTS idx_award_event ON award(event_id) WHERE deleted_at IS NULL;
CREATE INDEX IF NOT EXISTS idx_award_player ON award(player_id) WHERE deleted_at IS NULL;
CREATE INDEX IF NOT EXISTS idx_award_game ON award(game_id) WHERE deleted_at IS NULL;
