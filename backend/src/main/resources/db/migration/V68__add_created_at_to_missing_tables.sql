-- V68: Backfill created_at on tables that lacked the column (issue #525)
--
-- Decision summary:
--   teams, players, games,
--   event_packages,
--   player_event_registrations,
--   team_needs, fields,
--   event_divisions,
--   coach_division_scope          — these tables were created (V1, V10, V11, V36) without created_at.
--   event_registrations, media,
--   invite_redemptions,
--   release_records                — these tables carry domain-event timestamps (registered_at,
--                                    uploaded_at, redeemed_at, released_at) that are semantically
--                                    distinct from "row created" metadata.  We add created_at here
--                                    so BaseEntity can supply it uniformly, while keeping the
--                                    domain-event column intact (see entity Javadoc).
--
-- Existing rows receive NOW() as a best-effort backfill; the exact creation time is unknown.
-- @CreationTimestamp in BaseEntity supplies the value on all ORM inserts; DEFAULT NOW() only serves to backfill pre-existing rows and direct SQL inserts.

-- Tables originally missing created_at
ALTER TABLE teams                      ADD COLUMN IF NOT EXISTS created_at TIMESTAMP NOT NULL DEFAULT NOW();
ALTER TABLE players                    ADD COLUMN IF NOT EXISTS created_at TIMESTAMP NOT NULL DEFAULT NOW();
ALTER TABLE games                      ADD COLUMN IF NOT EXISTS created_at TIMESTAMP NOT NULL DEFAULT NOW();
ALTER TABLE team_needs                 ADD COLUMN IF NOT EXISTS created_at TIMESTAMP NOT NULL DEFAULT NOW();
ALTER TABLE fields                     ADD COLUMN IF NOT EXISTS created_at TIMESTAMP NOT NULL DEFAULT NOW();
ALTER TABLE event_divisions            ADD COLUMN IF NOT EXISTS created_at TIMESTAMP NOT NULL DEFAULT NOW();
ALTER TABLE coach_division_scope       ADD COLUMN IF NOT EXISTS created_at TIMESTAMP NOT NULL DEFAULT NOW();
ALTER TABLE event_packages             ADD COLUMN IF NOT EXISTS created_at TIMESTAMP NOT NULL DEFAULT NOW();
ALTER TABLE player_event_registrations ADD COLUMN IF NOT EXISTS created_at TIMESTAMP NOT NULL DEFAULT NOW();

-- Divergent-timestamp tables — need created_at for BaseEntity, keep their domain columns
ALTER TABLE event_registrations        ADD COLUMN IF NOT EXISTS created_at TIMESTAMP NOT NULL DEFAULT NOW();
ALTER TABLE media                      ADD COLUMN IF NOT EXISTS created_at TIMESTAMP NOT NULL DEFAULT NOW();
ALTER TABLE invite_redemptions         ADD COLUMN IF NOT EXISTS created_at TIMESTAMP NOT NULL DEFAULT NOW();
ALTER TABLE release_records            ADD COLUMN IF NOT EXISTS created_at TIMESTAMP NOT NULL DEFAULT NOW();
