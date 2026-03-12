# Changelog

All notable changes to **Dtached** are documented here. This changelog is user-facing — language should be clear for non-technical stakeholders.

---

## [Unreleased] — 2026-03-12

### Bug Fixes
- **Event Banner Upload** — Fixed an issue where uploading a banner image for events (and coach team banners) would always fail with "Failed to upload banner image." The upload was pointing to a non-existent endpoint.

### Developer / Infrastructure
- **CI Workflows** — Consolidated two redundant CI workflow files (`ci.yml` + `ci-cd.yml`) into a single `ci.yml` that builds and tests both frontend and backend. Removed the automatic deploy step.
- **PR Review** — AI code review now also runs on pull requests targeting `main`, not just `dev`.
- **Feature Branch Workflow** — All changes now go through feature branches and pull requests instead of pushing directly to `dev`.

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
