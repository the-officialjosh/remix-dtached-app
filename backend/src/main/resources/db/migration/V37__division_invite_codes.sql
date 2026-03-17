-- V37: Add auto-generated invite codes to divisions table
-- Each division gets a player invite code and a coach invite code

ALTER TABLE divisions ADD COLUMN IF NOT EXISTS player_invite_code VARCHAR(30) UNIQUE;
ALTER TABLE divisions ADD COLUMN IF NOT EXISTS coach_invite_code VARCHAR(30) UNIQUE;

-- Backfill existing divisions with generated codes
-- Uses team_tag prefix + division name + random suffix
UPDATE divisions d
SET player_invite_code = UPPER(
    COALESCE(
        (SELECT SUBSTRING(t.team_tag, 1, 4) FROM teams t WHERE t.id = d.team_id),
        'TEAM'
    ) || '-' || REPLACE(d.name, ' ', '') || '-P-' || SUBSTRING(md5(random()::text), 1, 4)
)
WHERE d.player_invite_code IS NULL;

UPDATE divisions d
SET coach_invite_code = UPPER(
    COALESCE(
        (SELECT SUBSTRING(t.team_tag, 1, 4) FROM teams t WHERE t.id = d.team_id),
        'TEAM'
    ) || '-' || REPLACE(d.name, ' ', '') || '-C-' || SUBSTRING(md5(random()::text), 1, 4)
)
WHERE d.coach_invite_code IS NULL;

CREATE INDEX IF NOT EXISTS idx_divisions_player_invite ON divisions(player_invite_code);
CREATE INDEX IF NOT EXISTS idx_divisions_coach_invite ON divisions(coach_invite_code);
