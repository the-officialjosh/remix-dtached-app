-- V26: Add optional French translations for event name and description
ALTER TABLE tournament_events ADD COLUMN name_fr TEXT;
ALTER TABLE tournament_events ADD COLUMN description_fr TEXT;
