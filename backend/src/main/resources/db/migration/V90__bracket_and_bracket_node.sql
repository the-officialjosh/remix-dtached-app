-- Tournament v2 B.7: bracket and bracket_node tables.
-- bracket stores one elimination bracket per event (SINGLE_ELIM, DOUBLE_ELIM, or
-- CONSOLATION). bracket_node tracks each matchup slot within the bracket tree,
-- with self-referential winner/loser advancement pointers for double-elimination
-- routing.
--
-- References issue #756.

CREATE TABLE IF NOT EXISTS bracket (
    id              BIGSERIAL     PRIMARY KEY,
    event_id        BIGINT        NOT NULL REFERENCES tournament_events(id),
    bracket_type    VARCHAR(16)   NOT NULL CHECK (bracket_type IN ('SINGLE_ELIM','DOUBLE_ELIM','CONSOLATION')),
    created_at      TIMESTAMP     NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMP     NOT NULL DEFAULT NOW(),
    deleted_at      TIMESTAMP     NULL
);

CREATE INDEX IF NOT EXISTS idx_bracket_event_id
    ON bracket(event_id);

CREATE INDEX IF NOT EXISTS idx_bracket_deleted_at
    ON bracket(deleted_at) WHERE deleted_at IS NULL;

CREATE TABLE IF NOT EXISTS bracket_node (
    id                          BIGSERIAL   PRIMARY KEY,
    bracket_id                  BIGINT      NOT NULL REFERENCES bracket(id) ON DELETE CASCADE,
    node_number                 INTEGER     NOT NULL,
    round                       INTEGER     NOT NULL,
    position_in_round           INTEGER     NOT NULL,
    home_team_id                BIGINT      NULL REFERENCES teams(id),
    away_team_id                BIGINT      NULL REFERENCES teams(id),
    winner_team_id              BIGINT      NULL REFERENCES teams(id),
    game_id                     BIGINT      NULL REFERENCES games(id),
    winner_advances_to_node_id  BIGINT      NULL REFERENCES bracket_node(id),
    loser_advances_to_node_id   BIGINT      NULL REFERENCES bracket_node(id),
    seed_home                   INTEGER     NULL,
    seed_away                   INTEGER     NULL,
    created_at                  TIMESTAMP   NOT NULL DEFAULT NOW(),
    updated_at                  TIMESTAMP   NOT NULL DEFAULT NOW(),
    deleted_at                  TIMESTAMP   NULL
);

-- Unique active row per (bracket, node_number)
CREATE UNIQUE INDEX IF NOT EXISTS idx_bracket_node_uniq
    ON bracket_node(bracket_id, node_number) WHERE deleted_at IS NULL;

-- Lookup by bracket ordered by round/position
CREATE INDEX IF NOT EXISTS idx_bracket_node_bracket_round
    ON bracket_node(bracket_id, round);

-- Lookup by game
CREATE INDEX IF NOT EXISTS idx_bracket_node_game_id
    ON bracket_node(game_id);
