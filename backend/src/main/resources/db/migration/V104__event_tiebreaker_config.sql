-- Tournament v2 B.3: per-event tiebreaker configuration.
-- tiebreaker_order is a comma-separated list of TiebreakerType enum names
-- (e.g. 'HEAD_TO_HEAD,POINT_DIFFERENTIAL,POINTS_FOR,COIN_FLIP') applied in
-- order by StandingsService.computeSeeds to break ties within a division.
--
-- References issue #740.

CREATE TABLE IF NOT EXISTS event_tiebreaker_config (
    id                  BIGSERIAL     PRIMARY KEY,
    event_id            BIGINT        NOT NULL REFERENCES tournament_events(id),
    tiebreaker_order    VARCHAR(255)  NOT NULL DEFAULT 'HEAD_TO_HEAD,POINT_DIFFERENTIAL,POINTS_FOR,COIN_FLIP',

    created_at          TIMESTAMP     NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMP     NOT NULL DEFAULT NOW(),
    deleted_at          TIMESTAMP     NULL
);

-- At most one active config row per event.
CREATE UNIQUE INDEX IF NOT EXISTS idx_event_tiebreaker_config_event_uniq
    ON event_tiebreaker_config(event_id)
    WHERE deleted_at IS NULL;
