-- Tournament v2 — A.8 (#730): Venue + Field domain expansion.
--
-- Adds a `venues` table and extends the existing `fields` table with
-- venue-scoped columns (number, condition, weather, audit timestamps).
-- The existing `event_id` column on `fields` is preserved so that any
-- pre-existing event-scoped Field rows continue to work; new venue-scoped
-- fields use the nullable `venue_id` FK.

CREATE TABLE venues (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    location VARCHAR(500),
    capacity INTEGER,
    amenities JSONB,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP NOT NULL DEFAULT NOW(),
    deleted_at TIMESTAMP NULL,
    CONSTRAINT venues_name_location_unique UNIQUE (name, location)
);

ALTER TABLE fields ADD COLUMN venue_id BIGINT NULL REFERENCES venues(id);
ALTER TABLE fields ADD COLUMN field_number INT NULL;
ALTER TABLE fields ADD COLUMN field_condition VARCHAR(20) NULL
    CHECK (field_condition IS NULL
        OR field_condition IN ('EXCELLENT','GOOD','FAIR','POOR'));
ALTER TABLE fields ADD COLUMN weather_temp_celsius INT NULL;
ALTER TABLE fields ADD COLUMN weather_humidity_pct INT NULL;
ALTER TABLE fields ADD COLUMN last_condition_update_at TIMESTAMP NULL;

-- Existing fields table predates the soft-delete + updated_at convention.
-- Add them now so the Field entity can extend SoftDeletableEntity uniformly.
ALTER TABLE fields ADD COLUMN IF NOT EXISTS updated_at TIMESTAMP NOT NULL DEFAULT NOW();
ALTER TABLE fields ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMP NULL;

-- Per-venue field number must be unique amongst live (non-deleted) rows only.
CREATE UNIQUE INDEX uq_fields_venue_number
    ON fields(venue_id, field_number)
    WHERE venue_id IS NOT NULL
      AND field_number IS NOT NULL
      AND deleted_at IS NULL;
