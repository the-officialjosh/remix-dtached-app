# Changelog

All notable changes to **Dtached** are documented here. This changelog is user-facing — language should be clear for non-technical stakeholders.

---

## [Unreleased] — 2026-04-09

### Bug Fixes

- **Team permissions** — Coaches and team staff can now approve requests, update divisions, and manage recruiting only for teams they are actually assigned to.
- **Staff-only tools** — Platform-wide staff dashboards and approval tools are now restricted to admin and staff accounts.
- **Password safety** — Changing or resetting a password now signs out older sessions so outdated logins stop working.
- **Event payments** — Team entry checkout now validates team ownership and applies paid coverage only to the players included in that purchase.
- **Coach and event screens** — Fixed several frontend data-shape issues that could break roster, events, and dashboard flows while still allowing builds to pass.

### Improvements

- **Release checks** — Frontend lint and type validation are passing again, making broken UI contracts easier to catch before deployment.
- **Coach registration flow** — Team event registration now keeps division, slot, and player assignment data aligned with the payment flow used after sign-up.
- **Rules page** — Added a Rules & Regulations page to the site navigation so players, coaches, and families can review the event rulebook before game day.
- **Rules page localization** — The full rules page now switches between French and English, and the extra organizer note badge has been removed for a cleaner presentation.

## [v1.1.0] — 2026-03-17

### New Features

- **Onboarding Tours** — Guided tour system for all roles (Player, Coach, Staff, Admin). Viewport-aware: steps are filtered at start time so mobile and desktop each get only reachable steps. Personalized welcome modal shows "Welcome, {name}!".
- **Division Management** — Coaches can create divisions, assign/reassign players via accordion UI, toggle staff division scopes, and view invite codes per division.
- **Mobile Bottom Tab Bar** — Player and Coach dashboards now have native mobile bottom navigation with a "More" overflow sheet for additional tabs.
- **Player Home Redesign** — Hero card with status strip, next steps checklist, quick nav grid, profile completion tracking, and team logo display.
- **Roster Privacy** — Players can only view teammates in their own division(s). New `/api/players/my-team` endpoint returns division-filtered roster.
- **Multi-Division Registration** — Players can select multiple divisions during registration instead of a single category.
- **Replay Tutorial** — Coaches and players can replay the onboarding tour from Settings.

### Improvements

- **Mobile Dashboard Spacing** — Reduced excessive top padding on mobile dashboards (48px → 16px). Desktop unchanged.
- **Responsive Headers** — Player and Coach dashboard headers redesigned for mobile: smaller avatars, inline notification bell, tighter padding.
- **Staff Card Mobile** — Coach team tab staff cards truncate long emails, prevent badge wrapping on mobile.
- **Roster Enrichment** — Coach roster and team endpoints now include each player's active division name.
- **Public Roster Stripped** — Public team listing endpoint no longer leaks full roster data.
- **Coach Dashboard** — Streamlined overview (4 stat cards), alert chips, division ordering (Elite → 18U → 16U → 14U), invite codes per division.
- **Free Agent Division Filter** — Coaches can filter free agent search by division.
- **Staff Roles** — "Assistant Coach" displayed as "Coach" throughout the dashboard.

### Bug Fixes

- **Division Filtering** — Fixed players seeing rosters from all divisions; now restricted to their own.
- **Coach Tour** — Coach dashboard now correctly identifies as COACH role for onboarding (was showing player tour).
- **Tour Step Counter** — Steps are pre-filtered by viewport at tour start. No more auto-skip counter jumps.
- **Stray 0 in Status Strip** — Fixed React rendering `isVerified=0` as visible text.
- **Double API Prefix** — Removed double `/api/api` from player division reassignment endpoint.
- **Missing Translations** — Added all missing i18n keys for player home redesign, profile completion, and onboarding.
- **Onboarding Scroll Lock** — Tour no longer causes background scroll issues.
- **Admin User List** — Admin accounts no longer appear in admin dashboard user search.

### Developer / Infrastructure

- **Dashboard Widget Deduplication** — Shared `DashboardWidgets.tsx` components eliminated ~80 lines of duplicated code.
- **Test Coverage** — 150 frontend tests across 12 files, all passing. Cleaned 18 unused imports across backend tests.
- **No Database Migrations** — All backend changes use existing tables/repositories. No Flyway migration files added. Deploy with `docker-compose up -d --build`.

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
