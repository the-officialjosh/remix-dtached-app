-- V41: Add missing FK constraints on release_records and roster_movements.
-- These tables store audit data with raw IDs but had no referential integrity.
-- Phase 1: clean orphaned data that would violate constraints.
-- Phase 2: add FK constraints (plain, no cascade — preserves audit trails).

-- ── Phase 1: Clean orphaned data ──

DELETE FROM release_records
WHERE player_id NOT IN (SELECT id FROM players);

DELETE FROM release_records
WHERE team_id NOT IN (SELECT id FROM teams);

DELETE FROM release_records
WHERE released_by_user_id NOT IN (SELECT id FROM users);

DELETE FROM roster_movements
WHERE player_id NOT IN (SELECT id FROM players);

DELETE FROM roster_movements
WHERE team_id NOT IN (SELECT id FROM teams);

DELETE FROM roster_movements
WHERE performed_by_user_id IS NOT NULL
  AND performed_by_user_id NOT IN (SELECT id FROM users);

DELETE FROM roster_movements
WHERE previous_team_id IS NOT NULL
  AND previous_team_id NOT IN (SELECT id FROM teams);

-- ── Phase 2: Add FK constraints ──

ALTER TABLE release_records
  ADD CONSTRAINT fk_release_records_player
  FOREIGN KEY (player_id) REFERENCES players(id);

ALTER TABLE release_records
  ADD CONSTRAINT fk_release_records_team
  FOREIGN KEY (team_id) REFERENCES teams(id);

ALTER TABLE release_records
  ADD CONSTRAINT fk_release_records_released_by
  FOREIGN KEY (released_by_user_id) REFERENCES users(id);

ALTER TABLE roster_movements
  ADD CONSTRAINT fk_roster_movements_player
  FOREIGN KEY (player_id) REFERENCES players(id);

ALTER TABLE roster_movements
  ADD CONSTRAINT fk_roster_movements_team
  FOREIGN KEY (team_id) REFERENCES teams(id);

ALTER TABLE roster_movements
  ADD CONSTRAINT fk_roster_movements_performed_by
  FOREIGN KEY (performed_by_user_id) REFERENCES users(id);

ALTER TABLE roster_movements
  ADD CONSTRAINT fk_roster_movements_previous_team
  FOREIGN KEY (previous_team_id) REFERENCES teams(id);
