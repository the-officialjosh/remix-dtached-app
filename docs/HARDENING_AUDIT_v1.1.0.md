# v1.1.0 Hardening Audit

**Branch:** `feature/onboarding-i18n-hardening`  
**Date:** 2026-03-17  
**Tests:** 157 passed / 0 failed (13 files)

---

## Files Reviewed

| File | Lines | Status |
|---|---|---|
| `PlayerService.java` | 377 | ✅ Cleaned |
| `TeamService.java` | 224 | ✅ Clean |
| `MembershipService.java` | 461 | ✅ Clean |
| `PlayerController.java` | 85 | ✅ Clean |
| `CoachDivisionScopeRepository.java` | 16 | ✅ Clean |
| `PlayerDTO.java` | 46 | ✅ Clean |
| `OnboardingProvider.tsx` | 230 | ✅ Cleaned |
| `OnboardingOverlay.tsx` | 287 | ✅ Clean |
| `tourSteps.ts` | 305 | ✅ Clean |
| `types.ts` | 59 | ✅ Cleaned |
| `useOnboarding.ts` | 31 | ✅ Clean |
| `MobileTabBar.tsx` | 163 | ✅ Clean |
| `CoachDashboard.tsx` | 400 | ✅ Clean |
| `PlayerDashboard.tsx` | 1824 | ✅ Clean |
| `DivisionManager.tsx` | 482 | ✅ Clean |
| `OverviewTab.tsx` | 376 | ✅ Clean |
| `SettingsTab.tsx` | 747 | ✅ Clean |
| `translations.ts` | 1271 | ✅ Clean |
| `App.tsx` | 465 | ✅ Clean |

## Refactors Made

1. **`PlayerService.java`** — Replaced 8 inline fully-qualified class references with proper imports: `TeamDTO`, `DivisionAssignmentStatus`, `Set`, `Collectors`. Sorted imports alphabetically.
2. **`OnboardingProvider.tsx`** — Removed unused `useMemo` import.
3. **`types.ts`** — Removed dead `navigateTo` field from `TourStep` interface (defined but never used in any step or consumed by any component).

## Tests Added

| File | Tests | Coverage |
|---|---|---|
| `isStepReachable.test.ts` | 7 | Viewport filter: visible/hidden/missing elements, mobile fallback, both-hidden, primary-wins |

## Duplication Audit

| Area | Finding | Action |
|---|---|---|
| `OverviewTab` vs `DashboardWidgets` | OverviewTab has inline stat cards instead of using shared `MetricCard` | **Kept** — OverviewTab cards have `data-tour` attributes and specific grid layout for onboarding integration. Using shared widgets would require adding tour props to shared components, which would pollute the abstraction. |
| `MobileTabBar` vs sidebar nav | Tab items defined separately from sidebar nav items in both dashboards | **Kept** — Different data structures (primary + overflow for mobile, grouped nav for desktop). Merging would increase complexity. |
| `translations.ts` keys | Onboarding keys follow `onboarding.{role}.{step}_title/desc` pattern | **Clean** — Consistent naming, no duplicates across roles. |

## Code Quality Checks

| Check | Result |
|---|---|
| `npx tsc --noEmit` | ✅ Zero errors |
| `npx vite build` | ✅ Clean build |
| `console.log` in changed files | ✅ None found |
| `any` types in changed files | ✅ None found |
| `TODO`/`FIXME`/`HACK` markers | ✅ None found |
| Backend `./mvnw compile` | ✅ Clean |
| Unused imports | ✅ All removed |
| Dead code / dead fields | ✅ All removed |

## Non-Blocking Follow-ups

- `PlayerDashboard.tsx` at 1824 lines could benefit from extracting `HomeTab`, `EventsTab`, etc. into separate files. Not blocking — the internal functions are well-scoped.
- The Vite build warns about chunk size. Consider `build.rollupOptions.output.manualChunks` for code splitting in a future optimization pass.
