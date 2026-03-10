-- §5.1: Team-context position field
-- When a coach assigns a position from the roster, it should not overwrite
-- the player's self-declared global position. This column stores the
-- team-specific position assignment.
ALTER TABLE players ADD COLUMN team_position VARCHAR(50);
