-- Tournament v2 B.4: per-event forfeit scoring defaults.
-- Allows each event to define the points-for / points-against applied to the
-- winner and loser of a forfeited game. When no row exists for an event,
-- StandingsService falls back to 20-0 at the application layer.
--
-- References issue #744.

CREATE TABLE IF NOT EXISTS event_forfeit_defaults (
    id                     BIGSERIAL    PRIMARY KEY,
    event_id               BIGINT       NOT NULL REFERENCES tournament_events(id),
    forfeit_winner_score   INTEGER      NOT NULL DEFAULT 20,
    forfeit_loser_score    INTEGER      NOT NULL DEFAULT 0,

    created_at             TIMESTAMP    NOT NULL DEFAULT NOW(),
    updated_at             TIMESTAMP    NOT NULL DEFAULT NOW(),
    deleted_at             TIMESTAMP    NULL
);

-- At most one active defaults row per event.
CREATE UNIQUE INDEX IF NOT EXISTS idx_event_forfeit_defaults_event_uniq
    ON event_forfeit_defaults(event_id)
    WHERE deleted_at IS NULL;
