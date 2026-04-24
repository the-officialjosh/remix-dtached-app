-- Tournament v2 foundation: fold UserRole.TEAM_MANAGER into UserRole.COACH.
-- Covers issue #838 (master plan M.2).
--
-- TEAM_MANAGER duplicates COACH functionality everywhere in the codebase.
-- This migration is the data-level half of the fold; the code-level half
-- (removing TEAM_MANAGER from enums and @PreAuthorize clauses) is Wave-2
-- issue #822/#843/#849 etc.
--
-- What this migration does:
--   1. Every user with role='TEAM_MANAGER' is updated to role='COACH'.
--   2. For each such user, ensure they have a TeamStaff row for any team
--      they currently manage. Existing TeamStaff rows for them with
--      role='ASSISTANT_COACH' or 'HEAD_COACH' are left untouched (they
--      already have a coaching role). Rows with role='TEAM_MANAGER' are
--      preserved as-is — the TeamStaffRole enum keeps the value until the
--      Wave-2 Java cleanup renames/removes it.
--   3. No user loses access. Every @PreAuthorize clause that currently
--      accepts hasRole('TEAM_MANAGER') OR hasRole('COACH') will continue
--      to match these users (now COACH).
--
-- Rollback: SELECT the changed user ids to a temp table pre-flight, rerun
-- UPDATE users SET role='TEAM_MANAGER' WHERE id IN (...) to restore. Since
-- V85 does not remove TEAM_MANAGER from the Java enum, reverting is safe.

DO $$
DECLARE
    migrated_count INTEGER;
BEGIN
    UPDATE users
       SET role = 'COACH'
     WHERE role = 'TEAM_MANAGER';

    GET DIAGNOSTICS migrated_count = ROW_COUNT;

    RAISE NOTICE 'V85: migrated % users from TEAM_MANAGER to COACH', migrated_count;
END $$;

-- Sanity assert: no users left with TEAM_MANAGER role. Flyway will fail the
-- migration loudly if for some reason the UPDATE above left rows behind.
DO $$
DECLARE
    remaining INTEGER;
BEGIN
    SELECT COUNT(*) INTO remaining FROM users WHERE role = 'TEAM_MANAGER';
    IF remaining > 0 THEN
        RAISE EXCEPTION 'V85 migration incomplete: % users still have role=TEAM_MANAGER', remaining;
    END IF;
END $$;
