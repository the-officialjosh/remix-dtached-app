# Changelog

All notable changes to **Dtached** are documented here. This changelog is user-facing — language should be clear for non-technical stakeholders.

---

## [v1.1.0] — 2026-03-16

### New Features

- **Multi-Division Selection** — Players can now select multiple divisions (Elite, 18U, 16U, 14U) during registration instead of picking a single category. Applies to both team players and free agents.
- **Coach: Managed Divisions** — Coaches can now see which divisions they manage in the Settings tab.
- **Coach: Free Agent Division Filter** — Added a division filter dropdown to the free agent search, making it easier to find agents by division.
- **Admin: User Join Date** — The Users Management table now includes a "Joined" column.

### Improvements

- **Coach Dashboard: Cleaner Header** — Removed duplicate "Team Approved" and "Roster Open/Locked" status badges from the header — this information is already visible in the overview section.
- **Coach Dashboard: Streamlined Overview** — Reduced stat cards from 6 to 4 (Roster, Pending, Staff, Events). Removed redundant Lock Status and Approval Status cards.
- **Coach Dashboard: Invite Codes Moved** — Invite codes are now managed per-division instead of per-team. The team-level invite code has been removed; a "View Invite Codes & Divisions" link directs coaches to the Divisions tab.
- **Coach Dashboard: Division Column** — The team roster table now includes a Division column and sorting controls (by Division, Position, or Alphabetical).
- **Coach Dashboard: Division Ordering** — Divisions now display in hierarchy order (Elite → 18U → 16U → 14U) instead of alphabetical.
- **Coach Dashboard: Alert Chips** — Alert banners redesigned from full-width bars to compact inline chips.
- **Coach Dashboard: Division Display** — Overview now shows all unique divisions in the roster instead of a single category.
- **Staff Roles** — "Assistant Coach" is now displayed as "Coach" throughout the dashboard to align with the updated team structure.

### Bug Fixes

- **Admin: User List** — Admin accounts no longer appear in the admin dashboard's user search results.
- **Coach Dashboard: Dropdown Gap** — Fixed excessive spacing between the team selector dropdown and its indicator arrow.
- **Coach Dashboard: Chevron Alignment** — Fixed misaligned chevron icon in the team selector.
- **Free Agent Search** — Fixed TypeScript error on division name property access.

### Developer / Infrastructure

- **Dashboard Widget Deduplication** — Consolidated inline stat cards, progress bars, alert banners, and quick actions across `StaffDashboard`, `ManagerOverviewTab`, and `OverviewTab` into shared `DashboardWidgets.tsx` components (`MetricCard`, `ProgressBar`, `AlertBanner`, `QuickActionGrid`, `DashboardPanel`). Eliminated ~80 lines of duplicated code.
- **Dead Code Removal** — Removed unused `DivisionMultiSelect.tsx` (created but never imported).
- **Test Coverage** — Added 31 new `DashboardWidgets` component tests covering all 9 shared widgets. Total test count: 131 frontend tests across 11 files. Previous 484 backend+frontend total expanded further.
- **Test Coverage Expansion** — Added 209 new automated tests across 25 test files, bringing total from 275 to 484. Covers backend services (56), controllers (99), and frontend components (54). All tests pass.

## [v1.0.3] — 2026-03-13

### New Features

- **Dark / Light Mode** — A theme toggle now appears in the header. Users can switch between dark and light mode; preference is saved locally.
- **Admin: Dual Feature Controls** — Each section in the Feature Visibility settings now has two controls: "Show in Nav" (hide the page from the header entirely) and "Enable Data" (toggle between live data and a "Coming Soon" placeholder). This replaces the old single toggle.

### Improvements

- **Leaderboard** — The "Coming Soon" placeholder now shows a team standings skeleton table (Team, W, L, PTS) above the existing player leaders skeleton, previewing how future data will be displayed.
- **Player Dashboard** — Refreshed layout with improved stat cards and mobile responsiveness.
- **Staff Dashboard** — Updated design with cleaner visual hierarchy.
- **Coach Dashboard** — Improved layout with better spacing and mobile-friendly adjustments.
- **Events Page** — Streamlined UI with reduced visual clutter.

### Bug Fixes

- **Admin: Support Badge** — Fixed a bug where the Support sidebar item incorrectly showed a "1" badge (it was accidentally using the pending coach applications count).
- **Dashboard: Email Confirmed** — Removed the persistent green "Email Confirmed" tag from the dashboard. The warning for unconfirmed emails remains; confirmed users no longer see unnecessary clutter.

### Developer / Infrastructure

- **Feature Flags** — Added `nav.*` settings keys for nav visibility alongside existing `feature.*` keys for content state. Backend `/settings/features` endpoint now returns both.
- **Dependencies** — Added `ThemeContext` for dark/light mode state management.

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
