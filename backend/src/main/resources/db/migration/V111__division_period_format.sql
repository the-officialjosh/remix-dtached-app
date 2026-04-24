-- Plan C.5 / #754: per-division period format + duration.
-- Enables 5v5 (4 quarters) and alternate youth formats alongside the
-- 7v7 default (2 halves, 20 min each). GameClockService.RESET uses
-- period_duration_seconds to snap the clock; scoring validates period
-- against the format's max.

ALTER TABLE event_divisions
    ADD COLUMN IF NOT EXISTS period_format VARCHAR(20) NOT NULL DEFAULT 'TWO_HALVES';

ALTER TABLE event_divisions
    ADD COLUMN IF NOT EXISTS period_duration_seconds INTEGER NOT NULL DEFAULT 1200;

ALTER TABLE event_divisions
    ADD CONSTRAINT event_divisions_period_format_chk
    CHECK (period_format IN ('TWO_HALVES', 'FOUR_QUARTERS'));

ALTER TABLE event_divisions
    ADD CONSTRAINT event_divisions_period_duration_chk
    CHECK (period_duration_seconds > 0 AND period_duration_seconds <= 7200);
