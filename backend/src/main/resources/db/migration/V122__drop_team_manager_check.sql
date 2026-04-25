-- M.6 [P2] (#861) — Defensively reject any new TEAM_MANAGER role assignment at the DB level.
--
-- V85 backfilled every TEAM_MANAGER user to COACH. At the Java layer the
-- UserRole enum still carries TEAM_MANAGER for one release as a rollback
-- safety valve (removal scheduled for M.6.2). This migration adds a CHECK
-- constraint on users.role so any code path that bypasses
-- AdminUserService validation (raw native query, manual SQL, future
-- regression) cannot reintroduce 'TEAM_MANAGER' rows.
--
-- Note on issue title: GitHub issue #861 reads "Migration V91" but V91 was
-- already consumed by player_game_stat from the E-group; V92, V93, V99,
-- V114-V118, V120 are also taken. V122 is the next free Wave-4 slot.
--
-- Schema today: users.role is VARCHAR(20) NULL (V1 + V3) with no CHECK
-- constraint. We add one fresh.
--
-- Valid roles after this migration (matches UserRole.java minus TEAM_MANAGER):
--   ADMIN, STAFF, COACH, PLAYER, plus NULL (pre-onboarding state, see V3).
--
-- Rollback: ALTER TABLE users DROP CONSTRAINT users_role_check;
-- (Java enum still carries TEAM_MANAGER; rolling back V85 + this constraint
-- restores the pre-Tournament-v2 behavior end-to-end.)

-- Pre-flight assertion: V85 must have eliminated all TEAM_MANAGER rows.
-- If any survived (e.g. someone wrote a fresh row between V85 and now),
-- fail loudly so we don't silently break their session.
DO $$
DECLARE
    stragglers INTEGER;
BEGIN
    SELECT COUNT(*) INTO stragglers FROM users WHERE role = 'TEAM_MANAGER';
    IF stragglers > 0 THEN
        RAISE EXCEPTION 'V122 cannot install CHECK: % users still have role=TEAM_MANAGER (V85 backfill regression)', stragglers;
    END IF;
END $$;

-- Drop any pre-existing constraint with the canonical name (idempotent rerun).
ALTER TABLE users DROP CONSTRAINT IF EXISTS users_role_check;

-- Install the tighter CHECK. NULL is permitted (matches V3 — pre-onboarding
-- users have no role assigned yet).
ALTER TABLE users
    ADD CONSTRAINT users_role_check
    CHECK (role IS NULL OR role IN ('ADMIN', 'STAFF', 'COACH', 'PLAYER'));
