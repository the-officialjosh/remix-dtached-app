-- Tournament v2 B.14: admin bracket-correction audit trail.
-- Every manual winner override on a bracket_node writes a row here so ops can
-- answer "who changed node X, when, and why" without digging through app logs.
-- Stored alongside (not inside) the general audit_log so bracket-specific
-- queries stay cheap and the (old, new) pair survives the audit_log schema.
--
-- References issue #811.

CREATE TABLE IF NOT EXISTS bracket_correction (
    id                  BIGSERIAL     PRIMARY KEY,
    bracket_node_id     BIGINT        NOT NULL REFERENCES bracket_node(id),
    old_winner_team_id  BIGINT        NULL REFERENCES teams(id),
    new_winner_team_id  BIGINT        NOT NULL REFERENCES teams(id),
    admin_user_id       BIGINT        NULL,
    reason              VARCHAR(500)  NULL,

    created_at          TIMESTAMP     NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMP     NOT NULL DEFAULT NOW(),
    deleted_at          TIMESTAMP     NULL
);

CREATE INDEX IF NOT EXISTS idx_bracket_correction_node
    ON bracket_correction(bracket_node_id)
    WHERE deleted_at IS NULL;
