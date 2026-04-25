-- V99: Livestream status lifecycle (issue #806)
--
-- Replace the is_live boolean with an explicit SCHEDULED|LIVE|ENDED lifecycle so
-- the public UI can distinguish "not started yet" from "ended" (previously both
-- rendered as "not live"). Keeps is_live populated as a derived flag so
-- existing queries and older clients keep working until they are migrated.

ALTER TABLE livestreams
    ADD COLUMN status VARCHAR(16) NOT NULL DEFAULT 'SCHEDULED';

UPDATE livestreams SET status = 'LIVE' WHERE is_live = TRUE;

ALTER TABLE livestreams
    ADD CONSTRAINT livestream_status_chk
        CHECK (status IN ('SCHEDULED','LIVE','ENDED'));

CREATE INDEX IF NOT EXISTS idx_livestream_status
    ON livestreams(status);
