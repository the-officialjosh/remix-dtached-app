-- Remove the legacy team-level invite_code column.
-- Division-level invite codes (team_divisions.player_invite_code / coach_invite_code)
-- and direct invites (team_invites.invite_code) remain untouched.

ALTER TABLE teams DROP CONSTRAINT IF EXISTS teams_invite_code_key;
ALTER TABLE teams DROP CONSTRAINT IF EXISTS uk_teams_invite_code;
ALTER TABLE teams DROP COLUMN IF EXISTS invite_code;
