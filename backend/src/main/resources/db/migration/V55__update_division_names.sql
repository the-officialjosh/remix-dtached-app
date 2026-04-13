-- ============================================================
-- V55: Update Division Names
-- Girls play FLAG football, boys play 7v7.
-- "Flag" is not a separate division — it IS the girls divisions.
-- "Elite" becomes "Elite Boys" (existing teams are boys 7v7).
-- Remove empty "Flag" and "18U" divisions.
--
-- Correct division list:
--   14U Boys (7v7), 14U Girls (Flag),
--   16U Boys (7v7), 16U Girls (Flag),
--   Elite Boys (7v7), Elite Girls (Flag)
-- ============================================================

-- ── 1. Rename "Elite" → "Elite Boys" (preserves invite codes) ──
UPDATE divisions
SET    name    = 'Elite Boys',
       name_fr = 'Élite Garçons'
WHERE  name = 'Elite';

-- ── 2. Rename gendered age-group divisions ──────────────────────
UPDATE divisions
SET    name    = '14U Boys',
       name_fr = '14U Garçons'
WHERE  name = '14U';

UPDATE divisions
SET    name    = '16U Boys',
       name_fr = '16U Garçons'
WHERE  name = '16U';

-- ── 3. Rename "18U" → "18U Boys" if players exist, else delete ─
-- Delete 18U divisions that have zero players assigned
DELETE FROM divisions
WHERE  name = '18U'
AND    id NOT IN (
    SELECT division_id FROM player_division_assignments
);

-- If any 18U divisions survive (they have players), rename them
UPDATE divisions
SET    name    = '18U Boys',
       name_fr = '18U Garçons'
WHERE  name = '18U';

-- ── 4. Remove empty "Flag" divisions ────────────────────────────
DELETE FROM divisions
WHERE  name = 'Flag'
AND    id NOT IN (
    SELECT division_id FROM player_division_assignments
);

-- If any "Flag" divisions survive (they have players), rename
-- to the girls equivalent based on the team's other divisions
UPDATE divisions
SET    name    = 'Elite Girls',
       name_fr = 'Élite Filles'
WHERE  name = 'Flag';

-- ── 5. Remove empty "18U Boys" / "18U Girls" divisions ──────────
DELETE FROM divisions
WHERE  name LIKE '18U%'
AND    id NOT IN (
    SELECT division_id FROM player_division_assignments
);
