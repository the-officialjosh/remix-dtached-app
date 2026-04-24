-- V98: Player highlight linking table (issue #798 / G.6)
--
-- A player_highlight ties a Media row to a Player with an optional label,
-- featured pin flag, and manual order index. Used to curate "best moment"
-- galleries on player profiles.

CREATE TABLE IF NOT EXISTS player_highlight (
    id          BIGSERIAL PRIMARY KEY,
    player_id   BIGINT  NOT NULL REFERENCES players(id),
    media_id    BIGINT  NOT NULL REFERENCES media(id) ON DELETE CASCADE,
    label       VARCHAR(40),
    is_featured BOOLEAN NOT NULL DEFAULT FALSE,
    order_index INTEGER NOT NULL DEFAULT 0,
    created_at  TIMESTAMP NOT NULL DEFAULT NOW(),
    deleted_at  TIMESTAMP,
    CONSTRAINT player_highlight_unique UNIQUE (player_id, media_id)
);

CREATE INDEX IF NOT EXISTS idx_player_highlight_player
    ON player_highlight(player_id)
    WHERE deleted_at IS NULL;
CREATE INDEX IF NOT EXISTS idx_player_highlight_featured
    ON player_highlight(player_id, is_featured, order_index)
    WHERE deleted_at IS NULL;
