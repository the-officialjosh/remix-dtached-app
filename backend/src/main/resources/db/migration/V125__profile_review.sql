-- Tournament v2 F.10: scouting profile admin review queue.
--
-- Tracks the moderation lifecycle for player scouting profiles. Each row is
-- one submission for review; admins approve / reject / request-changes and
-- the player can resubmit (which inserts a new row).
--
-- Also adds `is_public` to the players table. Defaults to FALSE so any newly
-- created/edited scouting profile is held back from the public surface until
-- an admin approves it.
--
-- References issue #790.

ALTER TABLE players
    ADD COLUMN IF NOT EXISTS is_public BOOLEAN NOT NULL DEFAULT FALSE;

CREATE TABLE IF NOT EXISTS profile_review (
    id            BIGSERIAL PRIMARY KEY,
    player_id     BIGINT      NOT NULL REFERENCES players(id) ON DELETE CASCADE,
    status        VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    submitted_at  TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reviewed_by   BIGINT      REFERENCES users(id),
    reviewed_at   TIMESTAMP,
    reason        VARCHAR(500),
    created_at    TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_profile_review_status
        CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'CHANGES_REQUESTED'))
);

CREATE INDEX IF NOT EXISTS idx_profile_review_player ON profile_review(player_id);
CREATE INDEX IF NOT EXISTS idx_profile_review_status ON profile_review(status);
