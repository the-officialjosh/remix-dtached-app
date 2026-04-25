-- Tournament v2 A.6 (#728): normalize games.status to the canonical
-- GameStatus enum vocabulary and lock it down with a CHECK constraint.
--
-- Background. V82 deferred enum normalization "until the lifecycle state
-- machine ships" so legacy writers using the old lowercase string vocabulary
-- ('scheduled', 'live', 'final', …) wouldn't break. A.6 (this migration)
-- ships that state machine via GameStatusTransitionService, so it's now safe
-- to coerce every row to the uppercase enum form and reject anything else.
--
-- Backfill. Map every known historical value to its canonical enum name.
-- Anything we don't recognize is bucketed to SCHEDULED — the safest fallback
-- for an unknown live-scoring state. The state machine will refuse to leave
-- SCHEDULED through any path that doesn't make sense.
--
-- CHECK constraint. After the backfill completes, every row is guaranteed to
-- match the enum set, so we can attach the constraint without IF NOT EXISTS
-- gymnastics. Future writers (including the entity default) MUST use the
-- enum name (uppercase) — the constraint will reject anything else.

UPDATE games
SET status = CASE UPPER(status)
    WHEN 'SCHEDULED'  THEN 'SCHEDULED'
    WHEN 'LIVE'       THEN 'LIVE'
    WHEN 'HALFTIME'   THEN 'HALFTIME'
    WHEN 'FINAL'      THEN 'FINAL'
    WHEN 'POSTPONED'  THEN 'POSTPONED'
    WHEN 'CANCELLED'  THEN 'CANCELLED'
    WHEN 'CANCELED'   THEN 'CANCELLED'
    WHEN 'FORFEIT'    THEN 'FORFEIT'
    WHEN 'NO_CONTEST' THEN 'NO_CONTEST'
    WHEN 'NOCONTEST'  THEN 'NO_CONTEST'
    WHEN 'NO CONTEST' THEN 'NO_CONTEST'
    ELSE 'SCHEDULED'
END
WHERE status IS NULL
   OR status <> CASE UPPER(status)
        WHEN 'SCHEDULED'  THEN 'SCHEDULED'
        WHEN 'LIVE'       THEN 'LIVE'
        WHEN 'HALFTIME'   THEN 'HALFTIME'
        WHEN 'FINAL'      THEN 'FINAL'
        WHEN 'POSTPONED'  THEN 'POSTPONED'
        WHEN 'CANCELLED'  THEN 'CANCELLED'
        WHEN 'CANCELED'   THEN 'CANCELLED'
        WHEN 'FORFEIT'    THEN 'FORFEIT'
        WHEN 'NO_CONTEST' THEN 'NO_CONTEST'
        WHEN 'NOCONTEST'  THEN 'NO_CONTEST'
        WHEN 'NO CONTEST' THEN 'NO_CONTEST'
        ELSE 'SCHEDULED'
      END;

ALTER TABLE games
    ADD CONSTRAINT games_status_enum_chk
    CHECK (status IN (
        'SCHEDULED', 'LIVE', 'HALFTIME', 'FINAL',
        'POSTPONED', 'CANCELLED', 'FORFEIT', 'NO_CONTEST'
    ));
