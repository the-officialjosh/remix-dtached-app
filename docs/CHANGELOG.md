# Changelog

All notable changes to **Dtached** are documented here. This changelog is user-facing — language should be clear for non-technical stakeholders.

---

## [v1.0.2] — 2026-03-12

### Bug Fixes

- **Event banner upload** — Fixed "Failed to add event banner" error caused by a mismatched upload endpoint path.
- **Hero section** — Restored the homepage hero to show static Dtached branding instead of pulling dynamic event names.

### Improvements

- **Admin: Coach Applications** — Completely redesigned. Application cards now display parsed structured data (Program, Division, Event Interest, Achievements, Strengths, Game Film) instead of raw text. Added summary stats and proper filter tabs.
- **Admin: Dashboard** — Full redesign. Replaced cluttered horizontal tab bar with a grouped sidebar navigation (Operations, Approvals, Analytics, System). Overview now features compact stat cards, attention action pills, and a 7-day registration trend chart powered by Recharts. Mobile-responsive with collapsible sidebar.

### Developer / Infrastructure

- **CI/CD** — Merged `ci.yml` and `ci-cd.yml` into a single consolidated workflow. Removed auto-promote step.
- **Dependencies** — Added `recharts` for admin dashboard charting.

---

## [v1.0.1] — 2026-03-12

### Bug Fixes

- **Negative timestamps** — Fixed a bug where recent activity timestamps could display as "-238m ago" due to server/client clock differences. Now correctly shows "Just now" instead.
- **Pricing label** — Home page now correctly shows "per player" instead of "per team", since entry fees are per-player pricing.
- **Team count** — Home page now shows actual registered team count instead of defaulting to 4 when data hasn't loaded.
- **Notification bell** — Fixed a broken import path that could cause build failures.
- **CI pipeline** — Fixed Maven wrapper error (`cannot open maven-wrapper.properties`) by switching to direct `mvn` command. Fixed JDK version (21→25) and Node version (20→22) in CI workflows.

### Improvements

- **Height & Weight selection** — Registration and profile forms now use scroll-friendly dropdown pickers (4'0"–7'0" for height, 80–350 lbs for weight) instead of plain text fields, reducing data entry errors.
- **Admin: Password Reset** — Admins can now reset a user's password directly from the User Management panel. The user will be prompted to set a new password on next login.
- **Admin: Team Interest Requests** — Redesigned the team onboarding request view with summary stats (Total/Pending/Approved/Rejected), improved coach contact cards, and a polished empty state.
- **Admin: Match Approvals** — Redesigned with summary stats, confirmation dialog before approve/reject, player photos, and clearer visual hierarchy.

### Developer / Infrastructure

- **ESLint** — Custom Dtached rules now wired up: `no-hardcoded-colors`, `no-arbitrary-design-values`, `no-react-router`. Run `npm run lint` to check.
- **Tests** — Added 12 new `timeAgo` frontend tests and 5 `AdminService` password reset backend tests. Total: 38 frontend, ~10 backend.
- **PR Review** — New GitHub Actions workflow (`pr-review.yml`) runs AI code review on every PR to dev.
- **Documentation** — Centralized all docs in `docs/` folder with component docs, API reference, design tokens, and this changelog.

---

## [v1.0.0] — 2026-03-12

Initial major release.
