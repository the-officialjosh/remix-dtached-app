-- V49: Add free_agent_visible column to players table
-- Controls whether a player appears in the free agent market for coaches

ALTER TABLE players ADD COLUMN free_agent_visible BOOLEAN NOT NULL DEFAULT FALSE;

-- Set all existing players to not visible by default
UPDATE players SET free_agent_visible = FALSE;
