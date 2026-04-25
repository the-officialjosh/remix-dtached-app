-- Tournament v2 J.8: optional performance indexes on sponsor_placement.
--
-- V93 established the schema and a single-column idx_sponsor_placement_event
-- index sufficient for admin list views. Subsequent J-issues (J.2 admin CRUD,
-- J.4 public read, J.6 active-date filter) introduced hot query paths that
-- benefit from more targeted indexes. All partial on deleted_at IS NULL so
-- soft-deleted rows don't bloat the index.
--
--  - (event_id, slot): composite supporting admin grouping ("all placements
--    for event X grouped by slot") and the public read path that filters by
--    event and slot together.
--  - (sponsor_id): supports "which placements does this sponsor have?" plus
--    ON DELETE CASCADE cleanup when a sponsor is hard-deleted.
--  - (active_from, active_to): supports J.6's active-window filter where the
--    public query checks both bounds against NOW().
--
-- sponsor.is_active already has idx_sponsor_is_active from V93; not duplicated
-- here.
--
-- References issue #864.

CREATE INDEX IF NOT EXISTS idx_sponsor_placement_event_slot
    ON sponsor_placement(event_id, slot) WHERE deleted_at IS NULL;

CREATE INDEX IF NOT EXISTS idx_sponsor_placement_sponsor
    ON sponsor_placement(sponsor_id) WHERE deleted_at IS NULL;

CREATE INDEX IF NOT EXISTS idx_sponsor_placement_active_window
    ON sponsor_placement(active_from, active_to) WHERE deleted_at IS NULL;
