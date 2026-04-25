-- Tournament v2 foundation: minor-safety defaults on public player profiles.
-- Covers issue #778 (plan F.8). Required by issue #766 (plan D.6 — minor
-- safety default enforcement).
--
-- One row per player. Rows are inserted lazily by the service layer on first
-- public-profile read; this migration creates the table and backfills NOTHING
-- (defaults apply when a row is inserted).
--
-- Minor safety defaults: the master plan §13 decision 5 mandates
-- hide_dob = hide_city = hide_height_weight = TRUE for any player under 18.
-- The service layer will flip is_minor=TRUE on insert based on players.dob,
-- and admins can opt out only with parent confirmation (future workflow).

CREATE TABLE IF NOT EXISTS player_privacy (
    id                   BIGSERIAL PRIMARY KEY,
    player_id            BIGINT NOT NULL UNIQUE REFERENCES players(id) ON DELETE CASCADE,
    is_minor             BOOLEAN NOT NULL DEFAULT FALSE,
    hide_dob             BOOLEAN NOT NULL DEFAULT TRUE,
    hide_city            BOOLEAN NOT NULL DEFAULT TRUE,
    hide_height_weight   BOOLEAN NOT NULL DEFAULT TRUE,
    hide_parent_contact  BOOLEAN NOT NULL DEFAULT TRUE,
    parent_consent_at    TIMESTAMP,
    parent_consent_by    VARCHAR(255),
    created_at           TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at           TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_player_privacy_player_id ON player_privacy(player_id);
