-- Tournament v2 E.3: persisted team-level rollup of player_game_stat (V91).
--
-- One row per (game, team, stat_definition) holding the aggregated value
-- per StatDefinition.aggregate_type (SUM / MAX / COUNT). Rows are recomputed
-- by TeamStatAggregationService.recalculate(gameId) inside the same
-- transaction as the player stat mutation, so reads against this table are
-- guaranteed to be consistent with the underlying player stats.
--
-- Soft-deletable for parity with the rest of the event domain, though the
-- service today wipes-and-rewrites rather than soft-deleting.
--
-- References issue #752.

CREATE TABLE IF NOT EXISTS team_game_stat (
    id                    BIGSERIAL PRIMARY KEY,
    game_id               BIGINT       NOT NULL REFERENCES games(id) ON DELETE CASCADE,
    team_id               BIGINT       NOT NULL REFERENCES teams(id) ON DELETE CASCADE,
    stat_definition_id    BIGINT       NOT NULL REFERENCES stat_definition(id) ON DELETE RESTRICT,
    stat_value            BIGINT       NOT NULL DEFAULT 0,
    created_at            TIMESTAMP    NOT NULL DEFAULT NOW(),
    updated_at            TIMESTAMP    NOT NULL DEFAULT NOW(),
    deleted_at            TIMESTAMP    NULL,
    CONSTRAINT uq_team_game_stat_game_team_def
        UNIQUE (game_id, team_id, stat_definition_id)
);

CREATE INDEX IF NOT EXISTS idx_team_game_stat_game
    ON team_game_stat(game_id) WHERE deleted_at IS NULL;

CREATE INDEX IF NOT EXISTS idx_team_game_stat_team
    ON team_game_stat(team_id) WHERE deleted_at IS NULL;

CREATE INDEX IF NOT EXISTS idx_team_game_stat_stat_def
    ON team_game_stat(stat_definition_id) WHERE deleted_at IS NULL;
