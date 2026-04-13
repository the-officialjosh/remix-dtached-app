-- V54: Fill NULL invite codes on ANY division that has them missing.
-- Previous backfill migrations (V44, V53) only inserted new divisions
-- for teams that had ZERO divisions. But some teams have divisions
-- (created by V36 seed) with NULL invite codes because V37's backfill
-- ran before these teams existed.
-- This migration fixes ALL divisions with null codes, regardless of
-- when or how they were created.

UPDATE divisions d
SET player_invite_code = UPPER(
    COALESCE(
        (SELECT SUBSTRING(t.team_tag, 1, 4) FROM teams t WHERE t.id = d.team_id),
        'TEAM'
    ) || '-' || REPLACE(UPPER(d.name), ' ', '') || '-P-' || SUBSTRING(md5(random()::text), 1, 4)
)
WHERE d.player_invite_code IS NULL;

UPDATE divisions d
SET coach_invite_code = UPPER(
    COALESCE(
        (SELECT SUBSTRING(t.team_tag, 1, 4) FROM teams t WHERE t.id = d.team_id),
        'TEAM'
    ) || '-' || REPLACE(UPPER(d.name), ' ', '') || '-C-' || SUBSTRING(md5(random()::text), 1, 4)
)
WHERE d.coach_invite_code IS NULL;
