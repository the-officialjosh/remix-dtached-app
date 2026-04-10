-- V38: Drop confirmed-unused columns from players table.
-- middle_name: never populated by any service
-- current_program: declared on entity but never set
-- registration_status: redundant with status/membership_status, never set or queried

ALTER TABLE players DROP COLUMN IF EXISTS middle_name;
ALTER TABLE players DROP COLUMN IF EXISTS current_program;
ALTER TABLE players DROP COLUMN IF EXISTS registration_status;
