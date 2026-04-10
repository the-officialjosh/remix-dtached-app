-- V42: Remove legacy teams.division column.
-- The divisions table (V36) is now the sole source of truth for team divisions.
-- Ensure every team has at least one division before dropping the column.

INSERT INTO divisions (team_id, name, status, created_at)
SELECT t.id, COALESCE(t.division, 'Elite'), 'ACTIVE', NOW()
FROM teams t
WHERE NOT EXISTS (
    SELECT 1 FROM divisions d WHERE d.team_id = t.id
);

ALTER TABLE teams DROP COLUMN IF EXISTS division;
