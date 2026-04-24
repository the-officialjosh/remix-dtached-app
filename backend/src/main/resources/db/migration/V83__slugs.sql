-- Tournament v2 foundation: add URL-safe slug columns to tournament_events,
-- teams, event_divisions, and players. Enables public-page routing under
-- /events/{slug}, /teams/{slug}, /players/{slug} (Group D). Covers plan D.4
-- (issue #757).
--
-- For players the slug is intentionally separate from player_tag (which is a
-- short share-code) and is named scouting_slug to match the master plan's
-- Group F (Rankings / Recruiting / Scouting) naming.
--
-- Slugs are lower-case ASCII, dash-separated, max 120 chars, globally unique
-- per table (per-event for event_divisions). A PL/pgSQL function generates a
-- best-effort base slug from the entity name and appends the numeric id for
-- disambiguation during backfill so we never collide across historical rows.

CREATE OR REPLACE FUNCTION dtached_slugify(input TEXT)
RETURNS TEXT AS $$
DECLARE
    s TEXT;
BEGIN
    IF input IS NULL OR length(trim(input)) = 0 THEN
        RETURN 'entry';
    END IF;
    s := lower(unaccent_if_possible(input));
    -- strip non [a-z0-9] into single dashes, collapse runs, trim edges
    s := regexp_replace(s, '[^a-z0-9]+', '-', 'g');
    s := regexp_replace(s, '(^-+|-+$)', '', 'g');
    IF length(s) = 0 THEN
        s := 'entry';
    END IF;
    RETURN left(s, 100);
END;
$$ LANGUAGE plpgsql IMMUTABLE;

-- unaccent extension may not be installed. Provide a safe fallback that
-- returns the input unchanged when the unaccent() function is unavailable.
CREATE OR REPLACE FUNCTION unaccent_if_possible(input TEXT)
RETURNS TEXT AS $$
BEGIN
    BEGIN
        RETURN unaccent(input);
    EXCEPTION WHEN undefined_function THEN
        RETURN input;
    END;
END;
$$ LANGUAGE plpgsql IMMUTABLE;

ALTER TABLE tournament_events ADD COLUMN IF NOT EXISTS slug VARCHAR(120);
ALTER TABLE teams             ADD COLUMN IF NOT EXISTS slug VARCHAR(120);
ALTER TABLE event_divisions   ADD COLUMN IF NOT EXISTS slug VARCHAR(120);
ALTER TABLE players           ADD COLUMN IF NOT EXISTS scouting_slug VARCHAR(120);

-- Backfill existing rows with a deterministic slug = slugify(name)-{id}. The
-- id suffix guarantees uniqueness during backfill without requiring a retry
-- loop and is stable across runs.
UPDATE tournament_events
   SET slug = dtached_slugify(name) || '-' || id
 WHERE slug IS NULL;

UPDATE teams
   SET slug = dtached_slugify(name) || '-' || id
 WHERE slug IS NULL;

UPDATE event_divisions
   SET slug = dtached_slugify(name) || '-' || id
 WHERE slug IS NULL;

UPDATE players
   SET scouting_slug = dtached_slugify(COALESCE(first_name, '') || '-' || COALESCE(last_name, '')) || '-' || id
 WHERE scouting_slug IS NULL;

-- Unique indexes (partial to allow future rows with NULL slug to exist until
-- they are set, though the application layer always generates one on insert).
CREATE UNIQUE INDEX IF NOT EXISTS uq_tournament_events_slug ON tournament_events(slug) WHERE slug IS NOT NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uq_teams_slug             ON teams(slug)             WHERE slug IS NOT NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uq_players_scouting_slug  ON players(scouting_slug)  WHERE scouting_slug IS NOT NULL;
-- Divisions are unique per event, not globally.
CREATE UNIQUE INDEX IF NOT EXISTS uq_event_divisions_event_slug ON event_divisions(event_id, slug) WHERE slug IS NOT NULL;
