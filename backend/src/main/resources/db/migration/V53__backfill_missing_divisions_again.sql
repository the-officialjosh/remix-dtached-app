-- V53: Backfill divisions for teams that were provisioned without one.
-- Some teams created via approveAndProvision may have slipped through
-- without a division being created (timing issue with deploys).
-- This catches any team still missing a division and creates one with invite codes.

INSERT INTO divisions (team_id, name, status, created_at,
                       player_invite_code, coach_invite_code,
                       player_code_max_uses, player_code_use_count,
                       coach_code_max_uses, coach_code_use_count)
SELECT t.id, 'Elite', 'ACTIVE', NOW(),
       UPPER(LEFT(COALESCE(t.team_tag, 'TEAM'), 4) || '-ELITE-P-' || LEFT(MD5(RANDOM()::TEXT), 4)),
       UPPER(LEFT(COALESCE(t.team_tag, 'TEAM'), 4) || '-ELITE-C-' || LEFT(MD5(RANDOM()::TEXT), 4)),
       50, 0, 10, 0
FROM teams t
WHERE NOT EXISTS (SELECT 1 FROM divisions d WHERE d.team_id = t.id)
  AND t.deleted_at IS NULL;
