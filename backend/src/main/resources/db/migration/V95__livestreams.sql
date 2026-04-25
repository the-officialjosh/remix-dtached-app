-- V95: Livestream entity (issue #800)
--
-- A livestream is attached to either a specific game OR a tournament event
-- (tournament-wide broadcast / rotating feed). At least one target must be
-- set — enforced by CHECK.

CREATE TABLE IF NOT EXISTS livestreams (
    id          BIGSERIAL PRIMARY KEY,
    game_id     BIGINT REFERENCES games(id) ON DELETE CASCADE,
    event_id    BIGINT REFERENCES tournament_events(id) ON DELETE CASCADE,
    provider    VARCHAR(16) NOT NULL,
    url         TEXT        NOT NULL,
    title       VARCHAR(200),
    starts_at   TIMESTAMP,
    is_live     BOOLEAN     NOT NULL DEFAULT FALSE,
    created_at  TIMESTAMP   NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMP   NOT NULL DEFAULT NOW(),
    CONSTRAINT livestream_provider_chk
        CHECK (provider IN ('YOUTUBE','TWITCH','VIMEO','CUSTOM')),
    CONSTRAINT livestream_target_chk
        CHECK ((game_id IS NOT NULL) OR (event_id IS NOT NULL))
);

CREATE INDEX IF NOT EXISTS idx_livestream_game
    ON livestreams(game_id) WHERE game_id IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_livestream_event
    ON livestreams(event_id) WHERE event_id IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_livestream_live
    ON livestreams(is_live) WHERE is_live = TRUE;
