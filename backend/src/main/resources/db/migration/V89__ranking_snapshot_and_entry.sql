-- Tournament v2 F.1: immutable ranking snapshots and per-subject entries.
-- Stores computed rankings keyed by scope (season / event / division / sport format)
-- plus per-subject (player / team) entries with optional JSONB explanation.
-- Used by upcoming F.2 (compute service) and F.3 (ranking service) for leaderboards.
--
-- References issue #743.

CREATE TABLE IF NOT EXISTS ranking_snapshot (
    id                  BIGSERIAL PRIMARY KEY,
    scope_type          VARCHAR(32)  NOT NULL CHECK (scope_type IN ('SEASON', 'EVENT', 'DIVISION', 'SPORT_FORMAT', 'SPORT_FORMAT_DIVISION')),
    scope_ref           VARCHAR(128) NOT NULL,
    season              INTEGER      NULL,
    sport_format        VARCHAR(32)  NULL CHECK (sport_format IS NULL OR sport_format IN ('SEVEN_V_SEVEN', 'FIVE_V_FIVE_GIRLS_FLAG')),
    computed_at         TIMESTAMP    NOT NULL,
    created_at          TIMESTAMP    NOT NULL DEFAULT NOW()
);

-- Unique constraint: (scope_type, scope_ref, COALESCE(season, -1))
CREATE UNIQUE INDEX IF NOT EXISTS idx_ranking_snapshot_scope_uniq
    ON ranking_snapshot (scope_type, scope_ref, COALESCE(season, -1));

-- Index for recent-snapshot queries
CREATE INDEX IF NOT EXISTS idx_ranking_snapshot_computed_at_desc
    ON ranking_snapshot (computed_at DESC);

CREATE TABLE IF NOT EXISTS ranking_entry (
    id                  BIGSERIAL PRIMARY KEY,
    snapshot_id         BIGINT       NOT NULL REFERENCES ranking_snapshot(id) ON DELETE CASCADE,
    subject_type        VARCHAR(16)  NOT NULL CHECK (subject_type IN ('PLAYER', 'TEAM')),
    subject_id          BIGINT       NOT NULL,
    rank                INTEGER      NOT NULL,
    score               NUMERIC(10, 2) NOT NULL,
    explanation_json    JSONB        NULL,
    created_at          TIMESTAMP    NOT NULL DEFAULT NOW()
);

-- Unique constraint: one entry per subject per snapshot
CREATE UNIQUE INDEX IF NOT EXISTS idx_ranking_entry_snapshot_subject_uniq
    ON ranking_entry (snapshot_id, subject_type, subject_id);

-- Indexes for lookups
CREATE INDEX IF NOT EXISTS idx_ranking_entry_snapshot_id
    ON ranking_entry (snapshot_id);

CREATE INDEX IF NOT EXISTS idx_ranking_entry_subject_type_id
    ON ranking_entry (subject_type, subject_id);
