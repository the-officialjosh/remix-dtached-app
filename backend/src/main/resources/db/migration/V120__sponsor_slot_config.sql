-- Tournament v2 J.5 (#842): max-placements-per-slot configuration.
--
-- A single global row per SponsorSlot caps how many concurrent placements
-- the rendering layer will surface in that slot. Enforcement happens in
-- the service layer at placement-creation time; the SQL layer just stores
-- the config. Defaults are conservative (HERO=1, banners=3, footer=5).
--
-- The (slot) column is UNIQUE so there's exactly one row per enum value.
-- Slot values mirror com.dtached.sponsor.domain.enums.SponsorSlot.

CREATE TABLE IF NOT EXISTS sponsor_slot_config (
    id              BIGSERIAL   PRIMARY KEY,
    slot            VARCHAR(64) NOT NULL UNIQUE,
    max_placements  INT         NOT NULL DEFAULT 3,
    created_at      TIMESTAMP   NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMP   NOT NULL DEFAULT NOW(),
    CONSTRAINT sponsor_slot_config_slot_check CHECK (slot IN (
        'HERO',
        'SCHEDULE_BANNER',
        'STANDINGS_BANNER',
        'LIVESTREAM_PANEL',
        'RECAP_SECTION',
        'MEDIA_GALLERY',
        'FOOTER',
        'TEAM_PAGE'
    )),
    CONSTRAINT sponsor_slot_config_max_check CHECK (max_placements >= 1 AND max_placements <= 100)
);

INSERT INTO sponsor_slot_config (slot, max_placements) VALUES
    ('HERO',             1),
    ('SCHEDULE_BANNER',  3),
    ('STANDINGS_BANNER', 3),
    ('LIVESTREAM_PANEL', 2),
    ('RECAP_SECTION',    2),
    ('MEDIA_GALLERY',    4),
    ('FOOTER',           5),
    ('TEAM_PAGE',        2)
ON CONFLICT (slot) DO NOTHING;
