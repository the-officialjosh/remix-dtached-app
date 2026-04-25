-- D.6 minor-safety default enforcement (issue #766).
--
-- Backfills player_privacy rows for every existing player whose dob indicates
-- they are under 18 at migration time. Sets is_minor=TRUE and leaves the
-- already-TRUE hide_* defaults in place so PublicDtoFilter (D.5) hides DOB,
-- city, and height/weight on every public surface for minors.
--
-- Notes:
--   * player_privacy was created in V86; columns hide_dob/hide_city/
--     hide_height_weight already default TRUE. Inserts here just materialise
--     the row so PublicDtoFilter no longer falls through its conservative
--     "no row → hide everything" branch and admins can audit minors directly.
--   * players.dob is stored as VARCHAR (ISO 'YYYY-MM-DD' from the wizard's
--     <input type="date">). Rows whose dob is NULL, blank, or unparseable
--     are skipped — those will be evaluated lazily on the next profile save.
--   * 18+ players are NOT given a row here; PublicDtoFilter's conservative
--     default already protects them, and the service layer creates an
--     adult-default row (hide_*=FALSE) on first profile mutation.
--
-- DEFERRED to follow-up issue:
--   * Override-with-reason endpoint + audit log
--   * Parent-consent workflow
--   * Frontend admin override UI
--   * Bulk privacy bulk-update endpoint

INSERT INTO player_privacy (
    player_id,
    is_minor,
    hide_dob,
    hide_city,
    hide_height_weight,
    hide_parent_contact,
    created_at,
    updated_at
)
SELECT
    p.id,
    TRUE,
    TRUE,
    TRUE,
    TRUE,
    TRUE,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
FROM players p
WHERE p.dob ~ '^\d{4}-\d{2}-\d{2}$'
  AND age(CURRENT_DATE, to_date(p.dob, 'YYYY-MM-DD')) < interval '18 years'
  AND NOT EXISTS (
      SELECT 1 FROM player_privacy pp WHERE pp.player_id = p.id
  );
