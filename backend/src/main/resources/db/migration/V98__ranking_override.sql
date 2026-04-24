-- Tournament v2 F.6: manual rank override applied over computed snapshots.
-- An override is keyed by (scope_type, scope_ref, season, subject_type, subject_id)
-- and carries an override_rank — at read time RankingService applies the override,
-- then re-sorts entries by effective rank so the operator's call beats the
-- snapshot's algorithmic rank without touching the append-only snapshot itself.
--
-- Reason + created_by are required so every override is auditable. AuditService
-- also emits a log row via RANKING_OVERRIDE so the admin audit feed shows
-- the operator's intent next to the numbers.
--
-- References issue #767.

CREATE TABLE IF NOT EXISTS ranking_override (
    id              BIGSERIAL   PRIMARY KEY,
    scope_type      VARCHAR(32) NOT NULL CHECK (scope_type IN ('SEASON', 'EVENT', 'DIVISION', 'SPORT_FORMAT', 'SPORT_FORMAT_DIVISION')),
    scope_ref       VARCHAR(128) NOT NULL,
    season          INTEGER     NULL,
    subject_type    VARCHAR(16) NOT NULL CHECK (subject_type IN ('PLAYER', 'TEAM')),
    subject_id      BIGINT      NOT NULL,
    override_rank   INTEGER     NOT NULL CHECK (override_rank > 0),
    reason          TEXT        NOT NULL,
    created_by      BIGINT      NOT NULL,
    created_at      TIMESTAMP   NOT NULL DEFAULT NOW(),
    deleted_at      TIMESTAMP   NULL
);

-- One override per (scope, subject). Re-apply overwrites via upsert in the service.
CREATE UNIQUE INDEX IF NOT EXISTS idx_ranking_override_uniq
    ON ranking_override (scope_type, scope_ref, COALESCE(season, -1), subject_type, subject_id)
    WHERE deleted_at IS NULL;

CREATE INDEX IF NOT EXISTS idx_ranking_override_scope
    ON ranking_override (scope_type, scope_ref, season)
    WHERE deleted_at IS NULL;
