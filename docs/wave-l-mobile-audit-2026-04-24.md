# Wave L mobile audit — 2026-04-24

Audit of public pages at the three primary mobile viewport widths
(360 / 390 / 414 px) closing out the Wave-L (mobile-polish) gaps. Findings
were produced by reading the rendered Tailwind classes — no live browser
walk-through. Each finding lists viewport(s) where it manifests, a severity
(P0 / P1 / P2) and which downstream issue (#826/#833/#840/#847/#868) the fix
ships under.

## Scope of pages audited

| Page                     | Component                                                  |
|--------------------------|------------------------------------------------------------|
| Standings                | `components/pages/StandingsPage.tsx` + `team/StandingsTable.tsx` |
| Schedule                 | `components/pages/SchedulePage.tsx`                        |
| Live games               | `components/pages/LivePage.tsx`                            |
| Game detail              | `components/pages/GameDetailPage.tsx`                      |
| Leaderboard              | `components/pages/LeaderboardPage.tsx`                     |
| Public event             | `components/pages/PublicEventPage.tsx`                     |
| Public team              | `components/pages/PublicTeamPage.tsx`                      |
| Public player            | `components/pages/PublicPlayerPage.tsx`                    |
| Public scouting          | `components/pages/PublicScoutingPage.tsx`                  |
| Public event recap       | `components/pages/PublicEventRecapPage.tsx`                |
| Staff live-score portal  | `components/pages/StaffScorePage.tsx`                      |
| Media gallery            | `components/pages/MediaPage.tsx`                           |

## Findings

### Standings (#826)

* **[P1, all]** `StandingsPage.tsx` table hides `GP / PF / PA / PD / PCT` at
  `hidden md:table-cell` on phones. The remaining 6 columns fit at 360 px but
  the user stated mobile spec is "horizontal scroll with sticky team-name
  column" — so the hidden columns must come back and the team cell must stick.
  Also rows are clickable but row chrome doesn't expose a `min-h-[44px]` tap
  target, so an all-numeric narrow row is ~36 px tall.
* **[P1, all]** `team/StandingsTable.tsx` (admin/team-detail variant) renders
  11 cols (`#, Team, GP, W, L, T, PTS, PF, PA, PD, L5`) at full size. Wraps in
  `overflow-x-auto` already but #1 column (`Team`) scrolls out of view; user
  loses the row identity once they scroll.

**Fix shipped**: removed `hidden md:table-cell` / `hidden lg:table-cell` so all
cols render; wrapped tables in min-width to force horizontal scroll on phones;
added `sticky left-0` + matching solid background on the team cell so it stays
visible while scrolling.

### Brackets (#833) — CLOSED AS OBSOLETE

* **[N/A, all]** No standalone bracket page exists in the codebase yet. Carry-
  over assumption was wrong — Wave-K only wired bracket *generation* on the
  admin side; there is no public bracket render. Issue closed as **OBSOLETE
  for this wave**: cannot polish a page that is not yet built.
  Re-open when the bracket render lands.

  Verified `2026-04-24`: searching `frontend/src/components` for `bracket`
  returns no page-level component. Nothing to add collapsible-rounds or
  swipe-nav to. Tracking re-opening behind the actual bracket-render epic.

### Staff scoring (#840)

* **[P1, all]** `ScoreControl` increment / decrement buttons are
  `w-9 h-9` (= 36 × 36 px) — fail the 44 px iOS HIG / Android Material tap-
  target rule.
* **[P1, all]** The status `<select>` and `period`/`clock` `<input>`s have
  `py-2` (≈ 32 px tall). Fat-finger-prone in a sideline scoring scenario.
* **[P2, 360]** `grid grid-cols-2 gap-4` for home/away score boxes squeezes the
  team-name `<p>` into truncation at 360 px even when the name is short
  ("Lions"). Acceptable — the truncate is intentional.

**Fix shipped**: bumped `+/−` buttons to `min-h-[44px] min-w-[44px]`, raised
input/select padding to `py-3`, and ensured the submit button keeps its
`py-3` footprint (already 44 px+).

### Check-in (#847) — CLOSED AS OBSOLETE

* **[N/A, all]** No check-in / scanner page exists in `frontend/src/components/`
  yet — only the result-reason translation file at
  `lib/translations/checkin.ts`. Issue is **OBSOLETE** until the H-group
  shipped a UI surface; cannot polish a non-existent component. Recommend
  re-opening when `CheckInPage.tsx` lands.

  Verified `2026-04-24`: searching `frontend/src/components` for
  `check-?in|CheckIn|scanner` returns zero page components. The camera
  preview + manual fallback search will be designed alongside the
  CheckInPage component, not retro-fitted to a stub.

### Public pages — loading / offline / error states (#868)

The shared utilities `OfflineBanner`, `PageErrorState`, `PageListSkeleton`
already exist in `components/shared/PageStateBanner.tsx` (shipped under
L.9 / #853). Several public pages still don't use them:

* **[P1, all]** `PublicEventPage.tsx` — has `LoadingSpinner` + `ErrorBanner`,
  but no `OfflineBanner` and no retry affordance on errors.
* **[P1, all]** `PublicTeamPage.tsx` — same gap.
* **[P1, all]** `PublicPlayerPage.tsx` — same gap.
* **[P1, all]** `StandingsPage.tsx` — same gap.

Other public pages (`SchedulePage`, `LivePage`, `LeaderboardPage`,
`GameDetailPage`, `MediaPage`) already integrate these banners — verified by
grep.

**Fix shipped**: added `OfflineBanner` to the four pages above and replaced the
generic ErrorBanner with `PageErrorState` (with retry callback) on the four
pages above.

### Cross-cutting (P2 / no fix this wave)

* **[P2, 360]** `LivePage` "Watch" / "Refresh" pill buttons are `px-3 py-1.5`
  ≈ 30 px tall — failing tap-target. Tracked by W3-K / #890 (a11y) but worth
  re-checking after this PR lands.
* **[P2, 360]** `PublicMediaGallery` lightbox close `<button>` is `w-8 h-8`.
  Same comment.
* **[P2, all]** `MobileTabBar` already meets 44 px. No action.
