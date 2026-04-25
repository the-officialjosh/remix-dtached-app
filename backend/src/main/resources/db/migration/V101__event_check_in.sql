-- Issue #855 — H.7 event_check_in table + H.8 flag-state resolve columns.
--
-- Records an on-site check-in decision per (event, player). Status flows
-- PENDING -> (CHECKED_IN | FLAGGED | DENIED). FLAGGED rows track why they
-- were held and who resolved them via the resolved_* columns (H.8 folded
-- into this migration to save a Flyway slot).
--
-- FKs are loose on purpose: the checkin module keeps foreign keys as BIGINT
-- columns (no @ManyToOne) so the shipped checkin package does not import
-- Player/Team/TournamentEvent JPA entities. The DB still enforces referential
-- integrity via plain REFERENCES.

CREATE TABLE event_check_in (
  id BIGSERIAL PRIMARY KEY,
  event_id BIGINT NOT NULL REFERENCES tournament_events(id),
  player_id BIGINT NOT NULL REFERENCES players(id),
  team_id BIGINT NOT NULL REFERENCES teams(id),
  division_id BIGINT NOT NULL REFERENCES event_divisions(id),
  status VARCHAR(32) NOT NULL DEFAULT 'PENDING'
    CHECK (status IN ('CHECKED_IN', 'PENDING', 'FLAGGED', 'DENIED')),
  checked_in_by BIGINT REFERENCES users(id),
  notes TEXT,
  -- H.8 flag-state resolve columns (folded in to save a migration slot).
  resolved_reason VARCHAR(64),
  resolved_at TIMESTAMP,
  resolved_by BIGINT REFERENCES users(id),
  deleted_at TIMESTAMP,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  UNIQUE(event_id, player_id)
);

CREATE INDEX idx_event_check_in_event_status_created
  ON event_check_in(event_id, status, created_at) WHERE deleted_at IS NULL;
CREATE INDEX idx_event_check_in_player
  ON event_check_in(player_id) WHERE deleted_at IS NULL;
CREATE INDEX idx_event_check_in_event_team
  ON event_check_in(event_id, team_id) WHERE deleted_at IS NULL;
CREATE INDEX idx_event_check_in_event_division
  ON event_check_in(event_id, division_id) WHERE deleted_at IS NULL;
