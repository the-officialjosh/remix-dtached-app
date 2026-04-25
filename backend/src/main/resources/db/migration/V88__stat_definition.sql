-- Tournament v2 E.1: immutable stat definition seeds.
-- Stores metadata about game statistics captured in player_game_stat (E.2).
-- Each stat is scoped to a sport format (7V7, 5V5_GIRLS_FLAG) and side (OFF/DEF/SPECIAL),
-- with an aggregate strategy (SUM, MAX, COUNT) for standings computation.
--
-- References issue #741.

CREATE TABLE IF NOT EXISTS stat_definition (
    id                BIGSERIAL PRIMARY KEY,
    code              VARCHAR(64)  NOT NULL UNIQUE,
    label             VARCHAR(128) NOT NULL,
    description       TEXT         NULL,
    sport_format      VARCHAR(32)  NOT NULL CHECK (sport_format IN ('SEVEN_V_SEVEN', 'FIVE_V_FIVE_GIRLS_FLAG')),
    side              VARCHAR(16)  NOT NULL CHECK (side IN ('OFFENSIVE', 'DEFENSIVE', 'SPECIAL')),
    aggregate_type    VARCHAR(8)   NOT NULL CHECK (aggregate_type IN ('SUM', 'MAX', 'COUNT')),
    created_at        TIMESTAMP    NOT NULL DEFAULT NOW(),
    updated_at        TIMESTAMP    NOT NULL DEFAULT NOW()
);

-- Indexed for fast lookups by sport format and side.
CREATE INDEX IF NOT EXISTS idx_stat_definition_format_side
    ON stat_definition(sport_format, side);

-- 7v7 stats (9 rows)
INSERT INTO stat_definition (code, label, sport_format, side, aggregate_type)
VALUES
    ('7v7_passing_td',       'Passing TD',       'SEVEN_V_SEVEN', 'OFFENSIVE', 'SUM'),
    ('7v7_receiving_td',     'Receiving TD',     'SEVEN_V_SEVEN', 'OFFENSIVE', 'SUM'),
    ('7v7_rushing_td',       'Rushing TD',       'SEVEN_V_SEVEN', 'OFFENSIVE', 'SUM'),
    ('7v7_2pt_conversion',   '2PT Conversion',   'SEVEN_V_SEVEN', 'OFFENSIVE', 'SUM'),
    ('7v7_pat',              'PAT',              'SEVEN_V_SEVEN', 'OFFENSIVE', 'SUM'),
    ('7v7_interception',     'Interception',     'SEVEN_V_SEVEN', 'DEFENSIVE', 'SUM'),
    ('7v7_sack',             'Sack',             'SEVEN_V_SEVEN', 'DEFENSIVE', 'SUM'),
    ('7v7_flag_pulls',       'Flag Pulls',       'SEVEN_V_SEVEN', 'DEFENSIVE', 'SUM'),
    ('7v7_tackles_for_loss', 'Tackles for Loss', 'SEVEN_V_SEVEN', 'DEFENSIVE', 'SUM')
ON CONFLICT (code) DO NOTHING;

-- 5v5 girls flag stats (9 rows)
INSERT INTO stat_definition (code, label, sport_format, side, aggregate_type)
VALUES
    ('5v5girls_passing_td',       'Passing TD',       'FIVE_V_FIVE_GIRLS_FLAG', 'OFFENSIVE', 'SUM'),
    ('5v5girls_receiving_td',     'Receiving TD',     'FIVE_V_FIVE_GIRLS_FLAG', 'OFFENSIVE', 'SUM'),
    ('5v5girls_rushing_td',       'Rushing TD',       'FIVE_V_FIVE_GIRLS_FLAG', 'OFFENSIVE', 'SUM'),
    ('5v5girls_2pt_conversion',   '2PT Conversion',   'FIVE_V_FIVE_GIRLS_FLAG', 'OFFENSIVE', 'SUM'),
    ('5v5girls_pat',              'PAT',              'FIVE_V_FIVE_GIRLS_FLAG', 'OFFENSIVE', 'SUM'),
    ('5v5girls_interception',     'Interception',     'FIVE_V_FIVE_GIRLS_FLAG', 'DEFENSIVE', 'SUM'),
    ('5v5girls_sack',             'Sack',             'FIVE_V_FIVE_GIRLS_FLAG', 'DEFENSIVE', 'SUM'),
    ('5v5girls_flag_pulls',       'Flag Pulls',       'FIVE_V_FIVE_GIRLS_FLAG', 'DEFENSIVE', 'SUM'),
    ('5v5girls_tackles_for_loss', 'Tackles for Loss', 'FIVE_V_FIVE_GIRLS_FLAG', 'DEFENSIVE', 'SUM')
ON CONFLICT (code) DO NOTHING;
