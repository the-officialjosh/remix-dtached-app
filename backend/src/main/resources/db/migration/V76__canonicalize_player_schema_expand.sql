-- V76: Canonicalize Player schema — EXPAND phase (issue #688, W3b).
--
-- Goal: collapse the duplicate photo columns on `players` onto a single
-- canonical `photo_url`. This is the *expand* half of an
-- expand-then-contract rollout. The legacy column `player_photo_url`
-- stays in place until a follow-up CONTRACT migration drops it (see the
-- commented DROP at the bottom of this file).
--
-- Why two phases? Rolling deploys and rollback safety. If we drop the
-- legacy column in the same release that starts writing only to the
-- canonical one, an in-flight request served by the previous build can
-- still read/write the legacy column, and a rollback has no column to
-- read back.
--
-- This migration is idempotent-safe on a partially backfilled DB: the
-- WHERE clause only touches rows where the canonical slot is still
-- empty.

-- ─── 1. Backfill canonical photo_url ──────────────────────────────────
-- Populate `photo_url` from the legacy `player_photo_url` for any row
-- where the canonical slot is NULL and the legacy slot has a value.
-- (`photo_url` and `player_photo_url` already exist — see V1 / V9 — so
-- there are no ADD COLUMN statements in this migration.)
UPDATE players
SET    photo_url = player_photo_url
WHERE  photo_url IS NULL
  AND  player_photo_url IS NOT NULL;

-- ─── 2. Helpful index ────────────────────────────────────────────────
-- Public free-agent queries filter/sort by presence of a photo. A
-- partial index on non-null values keeps the index small.
CREATE INDEX IF NOT EXISTS idx_players_photo_url_not_null
    ON players (id)
    WHERE photo_url IS NOT NULL;

-- ─── 3. Future CONTRACT migration (DO NOT UNCOMMENT IN THIS PR) ──────
-- After at least one release cycle with:
--   (a) every reader migrated to `photo_url` (canonical);
--   (b) writers dual-writing `photo_url` + `player_photo_url`;
--   (c) production audit confirming no consumer relies on the legacy
--       column — follow-up migration V?? will execute:
--
--   ALTER TABLE players DROP COLUMN IF EXISTS player_photo_url;
--
-- Do NOT drop in this migration. Rollback safety depends on keeping
-- the legacy column readable for the duration of the expand window.
