-- Add French translation columns to event_packages and event_divisions
ALTER TABLE event_packages ADD COLUMN IF NOT EXISTS name_fr VARCHAR(255);
ALTER TABLE event_packages ADD COLUMN IF NOT EXISTS description_fr TEXT;
ALTER TABLE event_divisions ADD COLUMN IF NOT EXISTS name_fr VARCHAR(255);
