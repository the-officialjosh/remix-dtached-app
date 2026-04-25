-- Tournament v2 E.2: records individual player stat events tied to a game.
--
-- Each row captures a single tracked statistic (e.g. a passing TD) attributed
-- to a player for a game, referencing stat_definition (V88) for metadata such
-- as sport format / side / aggregate strategy.
--
-- Writers must hold UserEventScopeType.SCORER on the game's event, or be
-- global ADMIN / STAFF — enforced in PlayerStatService. Entries are soft-
-- deletable so a mistakenly recorded play can be reverted without losing
-- audit trail; the SQLRestriction on the entity filters deleted rows.
--
-- References issue #746.

CREATE TABLE IF NOT EXISTS player_game_stat (
    id                    BIGSERIAL PRIMARY KEY,
    game_id               BIGINT       NOT NULL REFERENCES games(id) ON DELETE CASCADE,
    player_id             BIGINT       NOT NULL REFERENCES players(id) ON DELETE CASCADE,
    stat_definition_id    BIGINT       NOT NULL REFERENCES stat_definition(id) ON DELETE RESTRICT,
    stat_value            INTEGER      NOT NULL DEFAULT 1,
    recorded_by_user_id   BIGINT       NULL REFERENCES users(id) ON DELETE SET NULL,
    occurred_at           TIMESTAMP    NULL,
    notes                 VARCHAR(512) NULL,
    created_at            TIMESTAMP    NOT NULL DEFAULT NOW(),
    deleted_at            TIMESTAMP    NULL
);

CREATE INDEX IF NOT EXISTS idx_player_game_stat_game
    ON player_game_stat(game_id) WHERE deleted_at IS NULL;

CREATE INDEX IF NOT EXISTS idx_player_game_stat_player
    ON player_game_stat(player_id) WHERE deleted_at IS NULL;

CREATE INDEX IF NOT EXISTS idx_player_game_stat_game_player
    ON player_game_stat(game_id, player_id) WHERE deleted_at IS NULL;

CREATE INDEX IF NOT EXISTS idx_player_game_stat_stat_def
    ON player_game_stat(stat_definition_id) WHERE deleted_at IS NULL;
