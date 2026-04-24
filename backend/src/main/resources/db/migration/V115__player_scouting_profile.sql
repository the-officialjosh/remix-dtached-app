-- Tournament v2 F.7: enhanced scouting profile fields on players.
--
-- Adds graduation_year (for recruiting relevance windows), plus JSONB
-- columns for team_history and awards so the public scouting page can
-- render structured timelines without a join-fanout. scouting_slug was
-- already added in V83 — F.7 reuses it as the public share key.
--
-- References issue #773.

ALTER TABLE players ADD COLUMN IF NOT EXISTS graduation_year INTEGER;
ALTER TABLE players ADD COLUMN IF NOT EXISTS team_history    JSONB;
ALTER TABLE players ADD COLUMN IF NOT EXISTS awards          JSONB;

-- Non-negative guard; NULL allowed (field is optional).
ALTER TABLE players ADD CONSTRAINT ck_players_graduation_year_range
    CHECK (graduation_year IS NULL OR (graduation_year BETWEEN 1900 AND 2100));

CREATE INDEX IF NOT EXISTS idx_players_graduation_year
    ON players(graduation_year) WHERE graduation_year IS NOT NULL;
