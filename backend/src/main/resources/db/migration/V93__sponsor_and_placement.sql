-- Tournament v2 J.1: sponsorship foundation — sponsors and their per-event
-- placements (slot-based banners, hero blocks, footer logos, etc.).
--
-- A sponsor is a globally-managed advertiser record; a sponsor_placement
-- binds one sponsor to one event and one rendering slot, with optional
-- active-date windows and a click counter (surfaced in later J-issues).
--
-- Follow-up issues in the J-group add filtering indexes (J.8), active-date
-- filtering queries (J.6), click tracking endpoints, and admin UI. This
-- migration establishes only the tables and the minimum indexing needed
-- for the admin listing use case.
--
-- References issue #786.

CREATE TABLE IF NOT EXISTS sponsor (
    id            BIGSERIAL PRIMARY KEY,
    name          VARCHAR(255)  NOT NULL,
    logo_url      VARCHAR(1024) NULL,
    website_url   VARCHAR(1024) NULL,
    description   TEXT          NULL,
    is_active     BOOLEAN       NOT NULL DEFAULT TRUE,
    deleted_at    TIMESTAMP     NULL,
    created_at    TIMESTAMP     NOT NULL DEFAULT NOW(),
    updated_at    TIMESTAMP     NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_sponsor_is_active
    ON sponsor(is_active) WHERE deleted_at IS NULL;

CREATE TABLE IF NOT EXISTS sponsor_placement (
    id            BIGSERIAL PRIMARY KEY,
    sponsor_id    BIGINT      NOT NULL REFERENCES sponsor(id) ON DELETE CASCADE,
    event_id      BIGINT      NOT NULL REFERENCES tournament_events(id) ON DELETE CASCADE,
    slot          VARCHAR(64) NOT NULL,
    active_from   TIMESTAMP   NULL,
    active_to     TIMESTAMP   NULL,
    click_count   BIGINT      NOT NULL DEFAULT 0,
    deleted_at    TIMESTAMP   NULL,
    created_at    TIMESTAMP   NOT NULL DEFAULT NOW(),
    updated_at    TIMESTAMP   NOT NULL DEFAULT NOW(),
    CONSTRAINT sponsor_placement_slot_check CHECK (slot IN (
        'HERO',
        'SCHEDULE_BANNER',
        'STANDINGS_BANNER',
        'LIVESTREAM_PANEL',
        'RECAP_SECTION',
        'MEDIA_GALLERY',
        'FOOTER',
        'TEAM_PAGE'
    ))
);

CREATE INDEX IF NOT EXISTS idx_sponsor_placement_event
    ON sponsor_placement(event_id) WHERE deleted_at IS NULL;
