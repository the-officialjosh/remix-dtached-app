-- V40: Drop orphaned player stat columns.
-- These were manually set by admins but have no game-level source of truth.
-- The leaderboard feature is being removed alongside this migration.

ALTER TABLE players DROP COLUMN IF EXISTS total_yards;
ALTER TABLE players DROP COLUMN IF EXISTS total_catches;
ALTER TABLE players DROP COLUMN IF EXISTS total_interceptions;
ALTER TABLE players DROP COLUMN IF EXISTS total_touchdowns;
ALTER TABLE players DROP COLUMN IF EXISTS total_pass_yards;
ALTER TABLE players DROP COLUMN IF EXISTS total_pass_attempts;
ALTER TABLE players DROP COLUMN IF EXISTS total_pass_completions;
ALTER TABLE players DROP COLUMN IF EXISTS total_sacks;
