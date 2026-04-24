package com.dtached.sponsor.domain.enums;

/**
 * Rendering slots where a sponsor logo/banner can appear on a tournament
 * event's public-facing surfaces.
 *
 * <p>Persisted as {@code VARCHAR} via {@code @Enumerated(EnumType.STRING)};
 * the DB-level {@code CHECK} constraint in V93 mirrors this list. Adding a
 * slot requires a migration to extend the check constraint.
 */
public enum SponsorSlot {
    HERO,
    SCHEDULE_BANNER,
    STANDINGS_BANNER,
    LIVESTREAM_PANEL,
    RECAP_SECTION,
    MEDIA_GALLERY,
    FOOTER,
    TEAM_PAGE
}
