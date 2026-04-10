-- V44: Backfill missing divisions for existing teams.
-- Teams provisioned before the division system have no entries in the divisions table,
-- which means they have no invite codes and can't invite players.

INSERT INTO divisions (team_id, name, status, created_at, player_invite_code, coach_invite_code)
SELECT t.id, 'Elite', 'ACTIVE', NOW(),
       UPPER(LEFT(t.team_tag, 4) || '-ELITE-P-' || LEFT(MD5(RANDOM()::TEXT), 4)),
       UPPER(LEFT(t.team_tag, 4) || '-ELITE-C-' || LEFT(MD5(RANDOM()::TEXT), 4))
FROM teams t
WHERE NOT EXISTS (SELECT 1 FROM divisions d WHERE d.team_id = t.id)
  AND t.team_tag IS NOT NULL;
