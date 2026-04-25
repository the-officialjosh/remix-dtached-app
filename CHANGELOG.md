# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [2.0.0] — 2026-04-24 — "Tournament v2"

Tournament v2 is a major release covering the full competition lifecycle:
schedule, live scoring, rankings, payments, sponsorship, media, check-in,
venues, and admin operations. The work spans 28 merged PRs delivered across
Waves 1 through 4.

### Public pages & UX

- #902: D-group public-page polish — refreshed event landing, schedule, and standings views.
- #908: Wave 2 D-group public-page upgrades — additional public surfaces and content density improvements.
- #890: K/L-partial — public-page UX polish alongside admin ops analytics groundwork.

### Schedule, scoring & game detail

- #900: Wave 3 A-group — full schedule view, scoring, game detail page, and drag-to-reschedule.
- #901: Wave 3 C-group — live scoring engine, polling, audit log, and permission checks.
- #911: A.6 — game status lifecycle state machine (scheduled → in-progress → final, with guards).
- #919: SchedulePage + GameDetailPage venue/field UI wiring.

### Rankings, awards & stats

- #896: F-group — rankings, manual overrides, and shareable ranking cards.
- #907: E-group closeout — team stats, leaderboards, awards, and top-performer surfaces.
- #909: F.1 + F.7 — rankings refinements and scouting profile pages.

### Tournament structure

- #892: Wave 2 A/B-group — A.3, B.5, B.9, B.10 tournament-structure foundations.
- #895: Wave 3 B-group — seeding logic, bracket generation, and admin ops controls.

### Media & livestreaming

- #893: Wave 2 G/H-group — `media_tag`, livestream metadata, and shared infrastructure (partial).
- #898: Wave 3 G-group — media visibility controls, livestream lifecycle, and event recap pages.

### Check-in & eligibility

- #893: QR check-in plumbing and `EligibilityService` (partial).
- #894: I.8 — wire payment status into `EligibilityService` so unpaid players are gated.
- #899: Wave 3 H-group (partial) — QR hardening, `event_check_in` table, resolve queue for ambiguous scans, and per-event rule config.

### Payments & commercial

- #891: I-group — payments, subscriptions, and commercial primitives.
- #897: J-group — sponsorship and presentation surfaces.
- #904: Wave 3 I-group — payments dashboard, audit trail, reconciliation flows, and refund tooling.

### Venues & fields

- #917: Venue + Field admin CRUD plus bulk field-condition update.
- #919: Public-facing venue/field surfacing on schedule and game detail pages.

### Admin operations

- #903: Wave 3 K-group — admin operations overview widgets.
- #912: Wave 2 M-group admin closeout.
- #913: Wave 3 H + J group closeout — remaining check-in and sponsorship tasks.

### Mobile

- #906: Wave L-group W3 — mobile polish across primary user surfaces.

### Security & infrastructure

- #915: Drop `TEAM_MANAGER` from `users.role` CHECK constraint (see Breaking changes).
- #916: Sponsor click-tracking endpoint with no-open-redirect protection.
- #914: W4 SHIPPED-claim closeouts — housekeeping across already-shipped tasks.
- #905: Competition-domain ERD documentation (Wave 1, #723).
- #890: Admin ops analytics groundwork (partial).

### Migrations

Flyway migrations span **V92 through V123** in this release. Apply in order on
upgrade; they cover the new competition, payments, media, check-in, venue, and
sponsorship schemas.

### Breaking changes

- **`TEAM_MANAGER` role removed** (#915). The `users.role` CHECK constraint no
  longer accepts `TEAM_MANAGER`. Any remaining users with this role must be
  migrated to `COACH` (or another supported role) before deploying. Frontend
  code paths and authorization checks referencing `TEAM_MANAGER` have been
  removed.

## [1.0.0] — 2025-XX-XX

Initial release.
