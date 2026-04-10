-- V39: Drop confirmed-unused columns from teams table.
-- l5: declared and mapped to DTO but never written by any service
-- social_links: declared on entity, no service/controller references
-- achievements: declared on entity, no service/controller references

ALTER TABLE teams DROP COLUMN IF EXISTS l5;
ALTER TABLE teams DROP COLUMN IF EXISTS social_links;
ALTER TABLE teams DROP COLUMN IF EXISTS achievements;
