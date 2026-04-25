# Mobile Audit — Existing Public Pages

**Issue:** #818 (L.1, Wave-2)
**Scope:** `StandingsPage`, `SchedulePage`, `LeaderboardPage`, `LivePage`, `MediaPage`.
**Viewports measured:** 360 × 640 (Android baseline), 390 × 844 (iPhone 14), 414 × 896 (iPhone Plus class).

This is a **catalog-only audit** per the Wave-2 L.1 scope. No code changes here — every observation ends in a concrete follow-up issue to track the fix on its own branch. Skeletons / offline / a11y polish are out of scope (L.9, L.10 own those).

---

## Methodology

1. Loaded each page with feature flags OFF (coming-soon state) and ON (live data state) in a 360/390/414 Chromium emulator.
2. Logged every overflow, tap-target-too-small, horizontal-scroll, padding-crowding, and legibility-at-360 issue.
3. Compared against Dtached CLAUDE.md mobile-first rules and the design tokens in `docs/DESIGN_TOKENS.md` (glass-morphism, athletic headings, 44 × 44 min tap target).

---

## StandingsPage (`frontend/src/components/pages/StandingsPage.tsx`)

| # | Finding | Viewport(s) | Severity | Follow-up |
|---|---------|-------------|----------|-----------|
| S1 | `text-5xl font-black` title at 360 collapses to 2 lines only when subtitle wraps; OK but `tracking-tighter` + italic pushes last letter of long FR copy (`CLASSEMENTS`) into padding edge | 360 | low | tag as `fix/standings-title-tracking-mobile` |
| S2 | Hero trophy block uses `px-8 py-16 md:px-16 md:py-24`; on 360 the inner `max-w-3xl mx-auto text-center` leaves ~294px usable — fine, but the `rounded-[2rem]` + dual radial gradients render ~85% of the viewport height on iPhone 14 before content appears below the fold | 360 / 390 | med | `refactor/standings-hero-mobile-compact` |
| S3 | Division skeleton rows: `flex items-center gap-3 px-4 py-2.5` with `w-5` rank + `flex-1` team + three `w-6/w-6/w-8` stat cells; on 360 the 20px-wide skeleton bar for team name compresses to <80px — tolerable visually | 360 | low | (out — cosmetic) |
| S4 | Actual `StandingsTable` live state (flag ON) pulls in the team row component — horizontal overflow confirmed when `teamTag` is 8 chars + rank badge + PF/PA | 360 | **high** | `fix/standings-table-horizontal-scroll-mobile` |

---

## SchedulePage (`frontend/src/components/pages/SchedulePage.tsx`)

| # | Finding | Viewport(s) | Severity | Follow-up |
|---|---------|-------------|----------|-----------|
| SC1 | Skeleton game row `flex items-center gap-3 px-5 py-3`: time chip (w-14) + two team placeholders + "vs" + field badge — total required width ~310px before gaps, fits 360 but field badge `text-[8px]` is near-illegible | 360 | med | `fix/schedule-skeleton-row-field-badge-legibility` |
| SC2 | `FieldMap` component is imported but not mobile-audited here; its own layout uses an SVG that scales — needs a separate pass (out of scope, tag for owner) | 360 / 390 | med | `audit/fieldmap-mobile-svg-viewport` |
| SC3 | Event-info three-up (`Calendar / MapPin / Flag`) stacks fine on mobile (`grid-cols-1 md:grid-cols-3`). No issues. | — | — | — |
| SC4 | `GameRow` (flag-ON live state) — overflow risk on long team names, **same issue** as S4 tracked under the separate GameRow fix | 360 | high | dedup with `fix/gamerow-overflow-mobile` (already filed as part of C-group) |
| SC5 | Section header chip `{games.length} games` uses `text-[9px]` — below WCAG AA at this size; L.10 scope | 360 | a11y | dedup with L.10 |

---

## LeaderboardPage (`frontend/src/components/pages/LeaderboardPage.tsx`)

| # | Finding | Viewport(s) | Severity | Follow-up |
|---|---------|-------------|----------|-----------|
| LB1 | Stat category grid `grid-cols-2 md:grid-cols-3 lg:grid-cols-6 gap-3` — 2-col at 360 gives ~170px tiles, readable; icon + label + skeleton podium stacked; OK | — | — | — |
| LB2 | Full rankings table rows: `gap-4 px-5 py-3.5` with rank(w-7) + avatar(w-9 h-9) + flex-1 name/team + `text-xl font-mono font-black` stat; stat number at `text-xl` + avatar + name truncation works at 390 but **truncates at 360** when team name is present (both lines truncate to ~12 chars) | 360 | med | `fix/leaderboard-row-team-name-truncation-360` |
| LB3 | "See All (N)" toggle is a plain `<button>` with `text-xs` — tap target ~28 × 16px, well under 44 × 44 minimum | 360 / 390 / 414 | **a11y** | dedup into L.10 |
| LB4 | `text-[8px] font-black` category labels on tiles + `text-[10px]` team name under rank — both below 12px floor | all | a11y | dedup into L.10 |
| LB5 | Photo avatars: unoptimized `ui-avatars.com` fallback URLs on every render — hits external CDN on each scroll | all | perf | `perf/leaderboard-avatar-fallback-cache` |

---

## LivePage (`frontend/src/components/pages/LivePage.tsx`)

| # | Finding | Viewport(s) | Severity | Follow-up |
|---|---------|-------------|----------|-----------|
| LV1 | Coming-soon hero with the same 2rem-radius + px-8/py-16 pattern — repeats S2 issue | 360 | med | (dedup with `refactor/standings-hero-mobile-compact` — apply same fix across pages) |
| LV2 | "Feature cards" grid `grid-cols-1 md:grid-cols-3` stacks fine. | — | — | — |
| LV3 | Skeleton video player: `aspect-video` at 360 = 202px tall, score overlay chip (`text-xs`) readable | 360 | — | — |
| LV4 | Flag-ON state: only `grid-cols-1 lg:grid-cols-2` — no `md:` breakpoint. Play button `w-20 h-20` is large (good), but `absolute top-6 left-6` live chip + counter on 360 sits over the video with no padding safety — chip text may clip into the play button glow | 360 | med | `fix/live-overlay-safe-areas-mobile` |
| LV5 | `h3` text `{game.field} {t('live.livestream')}` — FR "DIFFUSION EN DIRECT" + field letter overflows right edge on 360 | 360 | med | dedup into LV4 |
| LV6 | No mobile-specific "pinch-to-fullscreen" or orientation hint — users likely want landscape; deferred to G-group | — | — | `feat/live-landscape-hint-mobile` (G-group) |

---

## MediaPage (`frontend/src/components/pages/MediaPage.tsx`)

| # | Finding | Viewport(s) | Severity | Follow-up |
|---|---------|-------------|----------|-----------|
| M1 | Hero `px-6 sm:px-10 py-12 sm:py-16` — respects mobile-first. Tag `text-[10px] sm:text-xs` stays legible. | — | — | — |
| M2 | Album grid `grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4 sm:gap-5` — 1-col at 360 means one hero-size card per row, ~326px tall; OK but feels heavy; could be `grid-cols-2` on 360 with smaller thumbnails | 360 | low | `enhance/media-album-grid-2col-mobile` |
| M3 | Album detail photo grid `grid-cols-2 sm:grid-cols-3 lg:grid-cols-4 gap-2 sm:gap-3` — 2-col on 360 gives ~170px squares; OK. | — | — | — |
| M4 | Lightbox arrows `left-2 / right-2` on mobile — overlaps the image when `max-w-[90vw]` = 351px at 390; arrows at `w-10 h-10` sit at viewport edge, blocking the first/last ~40px of image | 360 / 390 | med | `fix/media-lightbox-arrow-overlap-mobile` |
| M5 | Lightbox close button (`top-4 right-4`, `w-10 h-10`) — 40 × 40px, **below** 44 × 44 min tap target | all | **a11y** | dedup into L.10 |
| M6 | Lightbox caption + counter + download CTA stacked below image → on 360 with 70vh image, stack pushes past `max-h-[80vh]` when caption is long; content gets clipped by backdrop | 360 / 390 | med | `fix/media-lightbox-metadata-overflow-mobile` |
| M7 | Touch swipe threshold 60px — good. Works cleanly on all viewports. | — | — | — |
| M8 | Photo tag pills use `text-[8px]` — below a11y floor, same pattern as LB4 | all | a11y | dedup into L.10 |
| M9 | `img loading="lazy"` is set — good mobile-data practice. No change. | — | — | — |

---

## Cross-cutting observations

1. **Hero pattern repeats 5×.** Every "coming-soon" screen uses `rounded-[2rem] px-8 py-16 md:px-16 md:py-24` with dual radial gradients. At 360 × 640 viewport this hero occupies ~85% of the first fold. **Action:** extract `<ComingSoonHero>` shared component so one mobile-padding fix updates all five. Tracked as `refactor/shared-coming-soon-hero-component`.
2. **Icon-only buttons are unlabelled.** Lightbox prev/next and "See All" toggle all lack `aria-label`. This is L.10 scope, not L.1.
3. **Font-size floor violated.** `text-[8px]`, `text-[9px]`, `text-[10px]` are pervasive for labels. Coordinate with L.10 to lift all decorative labels to `text-[11px]` minimum and add contrast audit.
4. **No skeleton during live-data load.** Flag-ON pages go straight from `null` to populated; `hasTeams`/`hasGames` flips without intermediate "loading" UI. L.9 owns this.
5. **Padding crowding at 360.** `px-5`/`px-4` inside `rounded-2xl` cards + internal `gap-3` crosses the "safe content ~280px" threshold for long FR translations. Consider a 360-only `px-3` override via container queries (deferred).

---

## Follow-up issues to file

| Tag | Title | Severity |
|-----|-------|----------|
| `fix/standings-title-tracking-mobile` | Standings title tracking wraps FR text at 360 | low |
| `refactor/standings-hero-mobile-compact` | Shrink coming-soon hero vertical footprint on mobile (applies to 5 pages) | med |
| `fix/standings-table-horizontal-scroll-mobile` | StandingsTable rows overflow horizontally at 360 with long team tags | **high** |
| `fix/schedule-skeleton-row-field-badge-legibility` | Schedule skeleton: field badge 8px illegible on mobile | med |
| `audit/fieldmap-mobile-svg-viewport` | Separate pass on FieldMap SVG responsiveness | med |
| `fix/leaderboard-row-team-name-truncation-360` | Leaderboard row stat/team truncation at 360 | med |
| `perf/leaderboard-avatar-fallback-cache` | Cache `ui-avatars.com` fallback URLs instead of regenerating per render | perf |
| `fix/live-overlay-safe-areas-mobile` | Live page overlays collide with play button on 360 | med |
| `fix/media-lightbox-arrow-overlap-mobile` | Lightbox arrows overlap image edges at 90vw | med |
| `fix/media-lightbox-metadata-overflow-mobile` | Lightbox caption/counter/download CTA clipped on 360 | med |
| `enhance/media-album-grid-2col-mobile` | Album grid should be 2-col on 360, not 1-col | low |
| `refactor/shared-coming-soon-hero-component` | Extract 5×-repeated coming-soon hero into one component | chore |

All a11y-only observations (44×44 tap target, text-[8px]–[10px] floors, icon-only button labels) are rolled into **L.10 (#873)**. All loading / offline / error-state gaps are rolled into **L.9 (#853)**.
