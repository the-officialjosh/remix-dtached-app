ALTER TABLE players ADD COLUMN preferred_division VARCHAR(10);

UPDATE players
SET preferred_division = CASE
  WHEN preferred_category ILIKE '14U%'   THEN 'U14'
  WHEN preferred_category ILIKE '16U%'   THEN 'U16'
  WHEN preferred_category ILIKE '18U%'   THEN 'U18'
  WHEN preferred_category ILIKE 'Elite%' THEN 'ELITE'
  ELSE NULL
END
WHERE preferred_category IS NOT NULL;

ALTER TABLE players DROP COLUMN preferred_category;
