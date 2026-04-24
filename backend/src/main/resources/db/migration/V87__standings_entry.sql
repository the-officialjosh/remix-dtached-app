-- Tournament v2 B.1: per-event standings ledger.
-- Each row tracks one team's cumulative record inside a specific event
-- (and optionally a division). Recomputed on every FINAL/FORFEIT transition
-- by StandingsService.recomputeForEvent().
--
-- References issue #736.

CREATE TABLE IF NOT EXISTS standings_entry (
    id                    BIGSERIAL PRIMARY KEY,
    event_id              BIGINT        NOT NULL REFERENCES tournament_events(id),
    team_id               BIGINT        NOT NULL REFERENCES teams(id),
    division_id           BIGINT        NULL     REFERENCES event_divisions(id),

    -- Record
    gp                    INTEGER       NOT NULL DEFAULT 0,
    w                     INTEGER       NOT NULL DEFAULT 0,
    l                     INTEGER       NOT NULL DEFAULT 0,
    t                     INTEGER       NOT NULL DEFAULT 0,

    -- Scoring
    pf                    INTEGER       NOT NULL DEFAULT 0,
    pa                    INTEGER       NOT NULL DEFAULT 0,
    pd                    INTEGER       NOT NULL DEFAULT 0,

    -- Points / ranking
    pts                   INTEGER       NOT NULL DEFAULT 0,
    win_pct               NUMERIC(5,4)  NOT NULL DEFAULT 0,

    -- Seeding
    seed                  INTEGER       NULL,
    manual_seed_override  BOOLEAN       NOT NULL DEFAULT FALSE,

    -- Audit
    created_at            TIMESTAMP     NOT NULL DEFAULT NOW(),
    updated_at            TIMESTAMP     NOT NULL DEFAULT NOW(),
    deleted_at            TIMESTAMP     NULL
);

-- Unique active row per (event, team, division).
-- COALESCE maps NULL division to 0 so NULLs are treated as equal in the index.
CREATE UNIQUE INDEX IF NOT EXISTS idx_standings_entry_uniq
    ON standings_entry(event_id, team_id, COALESCE(division_id, 0))
    WHERE deleted_at IS NULL;

-- Lookup by event+division (standings page)
CREATE INDEX IF NOT EXISTS idx_standings_entry_event_division
    ON standings_entry(event_id, division_id);

-- Lookup by team (team profile page)
CREATE INDEX IF NOT EXISTS idx_standings_entry_team
    ON standings_entry(team_id);
