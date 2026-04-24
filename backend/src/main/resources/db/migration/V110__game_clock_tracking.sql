-- Game clock server-side state (plan C.4 / #749). Columns complement the
-- existing games.clock_seconds (A.2) with a running flag and the wall-clock
-- instant the clock was last started. A future enhancement may derive live
-- elapsed time as (NOW() - clock_running_start_at) when is_clock_running is
-- true; MVP stores clock_seconds directly on every staff write.

ALTER TABLE games
    ADD COLUMN is_clock_running BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE games
    ADD COLUMN clock_running_start_at TIMESTAMP;
