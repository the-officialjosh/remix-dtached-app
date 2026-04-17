-- Adds optimistic-lock version column to event_registrations (issue #230).
-- Concurrent updateTeamRegistration calls now produce an OptimisticLockException
-- instead of silently overwriting each other.
ALTER TABLE event_registrations
    ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
