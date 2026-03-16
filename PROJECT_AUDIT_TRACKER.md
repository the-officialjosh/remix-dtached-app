# Dtached — Engineering Audit & Refactoring Tracker

> **Created**: 2026-03-16  
> **Status**: 🔍 Audit Complete — Awaiting Plan Approval  
> **Branch**: `staging`

---

## Executive Summary

Full audit of the Dtached codebase (React 19 + Vite frontend, Spring Boot 4 backend). **50+ frontend files, 24 controllers, 27 services, 34 repositories, 37 Flyway migrations** inspected.

**Good news:**
- 0 `console.log` violations, 0 `System.out` violations, 0 TODO/FIXME markers
- Clean Git conventions, working CI/CD, coherent component hierarchy
- 23 backend unit tests + 4 frontend test suites (46 tests)

**Critical issues found:**
- **60 `any` types** across frontend (violates project rule: "No `any` types")
- **88 raw `fetch()` calls** in admin components bypass the typed `apiService.ts`
- **20+ components** bypass `AuthContext` with direct `localStorage.getItem('dtached_token')`
- **11 backend services + ALL 24 controllers** have zero test coverage
- **Dead code**: `PremiumPaywall`, `PlayerCard`, empty dirs, root stale files

---

## Scope of Audit

| Area | Files Scanned | Method |
|------|--------------|--------|
| Frontend components | 50+ `.tsx` files across 9 dirs | `list_dir`, `grep_search`, `view_file` |
| Frontend lib | 9 files (contexts, api, utils) | Direct review |
| Backend controllers | 24 `.java` files | Full listing + stub analysis |
| Backend services | 27 `.java` files | Cross-reference with tests |
| Backend models/repos | 34 models, 34 repos | Listing |
| Config & DevOps | Docker, CI, `.env`, `.gitignore` | Direct review |
| Migrations | 37 Flyway SQL files | Listing |
| Root artifacts | All root-level files | Content review |
| Documentation | `docs/` directory (10 files) | Listing |

---

## Key Findings by Category

### 🔴 P0 — Dead Code (Safe to Remove)

| ID | Finding | Location | Risk | Action |
|----|---------|----------|------|--------|
| DC-1 | `PremiumPaywall.tsx` — never imported anywhere | `components/team/` | None | Delete |
| DC-2 | `PlayerCard.tsx` — replaced by `DigitalPlayerCard.tsx`, zero imports | `components/player/` | None | Delete |
| DC-3 | Empty `data/` directory — zero files | `frontend/src/data/` | None | Delete |
| DC-4 | Empty `hooks/` directory — zero files | `frontend/src/hooks/` | None | Delete |
| DC-5 | `pr_review.py` — old PR review script, 181 lines | Root | None | Delete |
| DC-6 | `test-tags.js` — standalone test script, 62 lines | Root | None | Delete |
| DC-7 | `Update.md` — 14-line stale artifact | Root | None | Delete |
| DC-8 | `plan.md` — 80-line old planning doc (gitignored but tracked) | Root | None | Delete |
| DC-9 | Root `package.json` — only has `node-fetch` dep, orphan | Root | Low | Delete |
| DC-10 | Root `package-lock.json` — corresponding lock file | Root | None | Delete |
| DC-11 | `.DS_Store` — macOS artifact | Root | None | Add to `.gitignore` + delete |

---

### 🟠 P1 — Architecture & Boundaries

| ID | Finding | Impact | Risk |
|----|---------|--------|------|
| AB-1 | **88 raw `fetch()` calls** in admin components bypass `apiService.ts` | Every admin component builds its own headers, error handling, and URL construction. No centralized error handling, no automatic token refresh, no request interceptors. | Medium — inconsistency, duplication, fragile auth |
| AB-2 | **20+ components** read `localStorage.getItem('dtached_token')` directly instead of using `useAuth().token` | If token key changes or storage strategy changes (e.g., httpOnly cookies), 20+ files need updating | Medium — coupling to implementation detail |
| AB-3 | **Monster files** — 6 components exceed 30KB (PlayerDashboard 74KB, CoachDashboard 59KB, EventManagement 53KB, TeamManagement 52KB, PlayerRegistration 39KB, EventsPage 35KB) | Hard to maintain, slow to review, difficult to test | Low — works but increases cognitive load |
| AB-4 | `admin/CoachDashboard.tsx` (59KB) duplicates much of `CoachDashboardRefactored.tsx` (17KB) — parallel implementations of coach functionality for admin view | Feature drift risk between the two coach dashboards | Medium |
| AB-5 | `GameController`/`TeamController` are public endpoints (no `@PreAuthorize`) — anyone can list games and teams without auth | Data exposure risk depends on what data is returned | Low — likely intentional for public pages |

---

### 🟡 P2 — Type Safety (Frontend)

| ID | Finding | Count | Action |
|----|---------|-------|--------|
| TS-1 | `useState<any>` and `useState<any[]>` across ~60 state declarations | 60 | Define interfaces in `types.ts` or co-located |
| TS-2 | `.map((t: any) =>`, `.map((p: any) =>` — inline `any` casts on array iterations | 50+ | Type the state properly |
| TS-3 | `catch { }` — empty/untyped catch blocks across admin components | ~20 | Add error typing |

---

### 🟡 P2 — Duplicated Logic

| ID | Finding | Occurrences | Action |
|----|---------|-------------|--------|
| DL-1 | Token + header construction pattern repeated in every admin component: `const token = localStorage...; const authHeaders = { 'Content-Type': 'application/json', Authorization: \`Bearer ${token}\` }` | 15+ files | Extract into shared hook or use `apiService` |
| DL-2 | Toast notification pattern duplicated identically: `const [toast, setToast] = useState<...>(null); const showToast = (msg, type) => { setToast({...}); setTimeout(...) }` | 10+ files | Extract `useToast()` hook |
| DL-3 | Role color mapping functions duplicated: `roleColor(role)` with identical switch/case | 3 files | Extract to `utils.ts` |
| DL-4 | Status icon/color logic duplicated across `TeamManagement`, `StaffDashboard`, admin views | 4+ files | Centralize in `utils.ts` |

---

### 🟡 P2 — Configuration & Environment

| ID | Finding | Risk |
|----|---------|------|
| CE-1 | Root `.env` contains hardcoded dev secrets (`JWT_SECRET`, `DB_PASSWORD`) — tracked in git history | Low — gitignored now but was committed previously |
| CE-2 | `docker-compose.staging.yml` exists alongside `docker-compose.yml` and `docker-compose.prod.yml` — 3 compose files with overlapping config | Drift risk |
| CE-3 | `eslint/` directory at root with custom rules — separate from frontend ESLint config | Confusing; may not be active |
| CE-4 | `.kiro/` directory — unknown IDE/tool config | Potential noise |

---

### 🔵 P3 — Testing Gaps

| ID | Finding | Coverage |
|----|---------|----------|
| TG-1 | **0 out of 24 controllers** have tests | 0% |
| TG-2 | **11 out of 27 services** have no tests: `AdminService`, `EmailService`, `EncryptionService`, `LoginTrackingService`, `MediaService`, `MembershipService`, `OAuthService`, `PaymentService`, `StorageService`, `TeamOnboardingService`, `TeamRequestService` | 59% |
| TG-3 | `GameServiceTest2.java` — naming violation (should be `GameServiceTest`) | N/A |
| TG-4 | Frontend: only 4 test files covering utility functions + SecuritySettings — no component tests for any page or admin panel | <5% |
| TG-5 | No integration tests for critical flows: registration, payment, team provisioning | 0% |

---

### 🔵 P3 — Naming & Conventions

| ID | Finding | Location |
|----|---------|----------|
| NC-1 | `GameServiceTest2.java` — numbered test file, unclear naming | Backend tests |
| NC-2 | `CoachDashboardRefactored.tsx` — "Refactored" suffix is a code smell; should just be `CoachDashboard.tsx` after the old one is retired or disambiguated | Frontend |
| NC-3 | Mixed snake_case/camelCase in API responses — frontend uses fallbacks like `u.first_name \|\| u.firstName` | Multiple components |
| NC-4 | `DataSeeder.java` in `config/` — seeds test data, should not run in production | Backend config |

---

### 🔵 P3 — Documentation Gaps

| ID | Finding | Status |
|----|---------|--------|
| DG-1 | `docs/EXPO_ARCHITECTURE.md` — references Expo mobile app that does not exist in repo | Stale |
| DG-2 | `docs/CHANGELOG.md` — may be outdated after recent work | Needs review |
| DG-3 | `README.md` at root — 1.3KB, minimal | Needs expansion |
| DG-4 | No API docs auto-generation (no Swagger/OpenAPI) | Missing |

---

### 🟠 P1 — Dependency & Framework Utilization

> Things built by hand that should use existing deps, framework features, or more idiomatic patterns.

#### Frontend — Unused or Underused Dependencies

| ID | Finding | Installed Dep | Current State | Recommendation |
|----|---------|--------------|---------------|----------------|
| FU-1 | **`date-fns` installed but never imported** — zero usages in entire codebase | `date-fns` | `timeAgo.ts` is hand-rolled (21 lines) doing manual ms→mins→hrs→days math | Either **use** `date-fns`'s `formatDistanceToNow()` and remove `timeAgo.ts`, or **remove** `date-fns` from deps. Don't ship unused deps. |
| FU-2 | **`recharts` used in only 1 file** (`AdminPage.tsx` for a single area chart) | `recharts` | Heavy charting library (400KB+) imported for one small chart | Keep for now, but consider lazy-loading or replacing with lightweight alternative |
| FU-3 | ~~`serve` in production `dependencies` instead of `devDependencies`~~ **CORRECTED**: `serve` is used in `"start"` script for production deployments | `serve` | Used by `"start": "serve dist -s -l ${PORT:-3000}"` — production start command | **Keep in `dependencies`** — moving would break Railway/Docker deployments |

#### Frontend — Hand-Rolled Logic vs Framework Patterns

| ID | Finding | What Exists | What's Being Done Instead | Recommendation |
|----|---------|-------------|--------------------------|----------------|
| FU-4 | **Custom i18n system** — `LanguageContext.tsx` + `translations.ts` (67KB) hand-managing language state and string lookup | `react-i18next` (industry standard, supports lazy loading, plurals, interpolation, namespaces) | Single monolithic `translations.ts` file with all strings for all languages. Manual `t('key')` wrapper. No lazy loading, no namespace splitting. | **Keep for now** — works and is deeply integrated. Flag for future: namespace splitting to reduce 67KB bundle impact. Full `react-i18next` migration would be large effort for limited gain. |
| FU-5 | **No React Error Boundary** — uncaught errors crash the entire app | React's built-in `ErrorBoundary` pattern (or `react-error-boundary` lib) | Nothing — no error boundaries anywhere | Add at minimum a root-level error boundary |
| FU-6 | **No `React.lazy()` / code-splitting** for admin dashboard | React's `lazy()` + `Suspense` (built-in) | All components loaded eagerly including heavy admin panels (200KB+ admin code) | Lazy-load admin, coach, staff dashboards behind auth check |
| FU-7 | **Toast system hand-rolled in 10+ files** — identical `useState<toast>` + `setTimeout` | Toast libraries (`react-hot-toast`, `sonner`) or extract custom hook | Copy-pasted toast pattern in every admin component | Extract `useToast()` hook at minimum; consider a lightweight toast lib |

#### Backend — Spring Boot Features Not Used

| ID | Finding | Spring Feature Available | What's Being Done Instead | Impact |
|----|---------|-------------------------|--------------------------|--------|
| FU-8 | **Manual `isBlank()` validation in 15+ controller methods** instead of Jakarta Bean Validation | `@Valid` + `@NotBlank`, `@Size`, `@Email` annotations on DTO fields — **already used on 3 DTOs** (`RegisterRequest`, `LoginRequest`, `PlayerRegistrationRequest`) | Controllers manually check `if (value == null \|\| value.isBlank()) throw new IllegalArgumentException(...)` | Inconsistent: some endpoints use framework validation, most do manual checks. Should extend `@Valid` to all request DTOs. |
| FU-9 | **15+ `Map<String, String>` request bodies** in `AdminController` | Typed DTOs with `@Valid` annotations | `@RequestBody Map<String, String> body` then manually extracting `body.get("field")` — no compile-time safety, no auto-validation | Replace with typed request DTOs (e.g., `AdminReplyRequest`, `RoleChangeRequest`, `PasswordResetRequest`) |
| FU-10 | **Zero `@Cacheable` usage** | Spring Cache abstraction (`@Cacheable`, `@CacheEvict`) | Repeated DB queries for rarely-changing data (team lists, platform settings, pricing tiers) | Add caching for hot, stable endpoints |
| FU-11 | **MapStruct used for only 4 out of 27 services** | MapStruct (already configured in `pom.xml`) | 23 services manually build DTOs with `new TeamDTO(); dto.setName(entity.getName()); ...` | Extend MapStruct mapper coverage — reduces boilerplate, compile-time type safety |
| FU-12 | **`GlobalExceptionHandler` exists but many controllers throw raw exceptions** | `@RestControllerAdvice` handles `IllegalArgumentException`, `BadCredentialsException`, etc. | Controllers throw `IllegalArgumentException` or `ResponseStatusException` inconsistently — some get caught, some don't | Standardize: all controllers should rely on `GlobalExceptionHandler` for error responses |
| FU-13 | **`DataSeeder.java` in production config** | Spring Profiles (`@Profile("dev")`) | Data seeder runs in `config/` with a `@Transactional` method — needs verification it skips production | Ensure `@Profile("!prod")` or environment guard exists |
| FU-14 | **No SpringDoc/OpenAPI** for API documentation | `springdoc-openapi` (auto-generates Swagger UI from controllers) | No auto-generated API docs; only hand-written `docs/API_REFERENCE.md` | Add `springdoc-openapi-starter-webmvc-ui` for /swagger-ui endpoint |

#### Backend — Idiomatic Patterns

| ID | Finding | Idiomatic Approach | Current Pattern |
|----|---------|-------------------|-----------------|
| FU-15 | `AdminController.java` is 22KB with 30+ endpoints | Split into domain-specific admin controllers: `AdminUserController`, `AdminTeamController`, `AdminEventController` | Single monolithic controller handling users, teams, events, settings, emails, applications |
| FU-16 | Service methods return raw entities to controllers | DTOs should be returned from service layer (already done in some services like `GameService`) | Mixed: some services return DTOs, others return entities that controllers manually transform |
| FU-17 | Missing `@Transactional` on multi-step operations | `@Transactional` on methods that perform multiple repo writes | Some operations (team provisioning, player transfers) span multiple writes without transaction safety |

---

## Risk Assessment Matrix

| Risk Level | Count | Examples |
|------------|-------|---------|
| 🔴 High | 0 | — |
| 🟠 Medium | 7 | AB-1 (raw fetch), AB-2 (direct localStorage), AB-4 (duplicate dashboards), TS-1 (any types), FU-8/FU-9 (manual validation), RO-2/RO-3 |
| 🟡 Low | 8 | Dead code, empty dirs, stale docs, naming issues |
| ⚪ Cosmetic | 5 | Monster file splitting, MapStruct coverage, README |

---

## Proposed Refactoring Batches

### Batch 1: Safe Removals ✂️
**Risk: None | Effort: Small | Dependencies: None**

Remove dead code and stale artifacts:
- [ ] Delete `PremiumPaywall.tsx`
- [ ] Delete `PlayerCard.tsx`
- [ ] Delete empty `data/` and `hooks/` directories
- [ ] Delete root stale files: `pr_review.py`, `test-tags.js`, `Update.md`, `plan.md`
- [ ] Delete root orphan `package.json` + `package-lock.json`
- [ ] Remove `.DS_Store` and add to `.gitignore`

### Batch 2: Token & Auth Centralization 🔐
**Risk: Low | Effort: Medium | Dependencies: None**

- [ ] Replace all `localStorage.getItem('dtached_token')` with `useAuth().token` across 20+ components
- [ ] Verify `apiService.ts` token provider is properly initialized

### Batch 3: Shared Utilities Extraction 🧩
**Risk: Low | Effort: Small | Dependencies: None**

- [ ] Extract `useToast()` hook from duplicated toast pattern
- [ ] Extract `roleColor()` to `utils.ts`
- [ ] Consolidate status icon/color utilities

### Batch 4: Naming & Convention Cleanup 🏷️
**Risk: Low | Effort: Small | Dependencies: Batch 1**

- [ ] Rename `GameServiceTest2.java` → `GameServiceTest.java`
- [ ] Rename `CoachDashboardRefactored.tsx` → `CoachDashboard.tsx` (update imports in `DashboardPage.tsx`)
- [ ] Rename `admin/CoachDashboard.tsx` → `admin/AdminCoachView.tsx` (disambiguate)

### Batch 5: Config & DevOps Cleanup ⚙️
**Risk: Low | Effort: Small | Dependencies: None**

- [ ] Remove or archive `eslint/` root directory if not active
- [ ] Review `docs/EXPO_ARCHITECTURE.md` for staleness
- [ ] Review `.kiro/` directory purpose
- [ ] Verify `DataSeeder.java` has production guards

### Batch 6: Type Safety Hardening (Deferred) 📐
**Risk: Medium | Effort: Large | Dependencies: Batch 2**

- [ ] Define proper TypeScript interfaces for all `any` state declarations
- [ ] Start with admin components → coach → player → shared
- [ ] ~60 declarations to type

### Batch 7: API Consolidation (Deferred) 🔄
**Risk: Medium | Effort: Large | Dependencies: Batch 2, 3**

- [ ] Migrate admin components from raw `fetch()` to `apiService.ts`
- [ ] ~88 fetch calls to migrate across 13 admin files

### Batch 8: Test Coverage (Deferred) 🧪
**Risk: None | Effort: Very Large | Dependencies: None**

- [ ] Add controller integration tests (24 controllers at 0%)
- [ ] Add missing service tests (11 services)
- [ ] Add frontend component tests for critical pages

---

## Dependencies & Blockers

| Batch | Depends On | Blocked By |
|-------|-----------|------------|
| Batch 1 | Nothing | Nothing |
| Batch 2 | Nothing | Nothing |
| Batch 3 | Nothing | Nothing |
| Batch 4 | Batch 1 (rename conflicts) | Nothing |
| Batch 5 | Nothing | User input on eslint/kiro dirs |
| Batch 6 | Batch 2 (need auth pattern settled) | Nothing |
| Batch 7 | Batch 2, 3 (hook extraction first) | Nothing |
| Batch 8 | Nothing | Time investment |

---

## Decisions Made

| # | Decision | Rationale |
|---|----------|-----------|
| 1 | Keep `GameController`/`TeamController` public (no auth) | These serve the public standings and schedule pages |
| 2 | Defer monster file splitting | Components work fine; splitting 74KB files is high-risk refactoring with limited immediate benefit |
| 3 | Defer API response standardization | Mixed snake_case/camelCase is handled by frontend fallbacks; fixing requires backend DTO changes |
| 4 | Prioritize dead code removal first | Zero-risk, immediate cleanliness benefit |
| 5 | Defer test coverage expansion | Important but very large effort; tag as follow-up |

---

## Assumptions

1. The `eslint/` root directory may be obsolete custom rules — need user confirmation before removal
2. `.kiro/` is IDE config that can be gitignored — need user confirmation
3. `DataSeeder.java` has environment guards — needs verification before flagging as risk
4. Backend API response format (snake_case vs camelCase) is intentionally mixed due to legacy

---

## Progress Checklist

- [x] Phase 1: Deep audit scan
- [x] Phase 2: Audit findings documented
- [ ] Phase 3: User review and approval
- [ ] Batch 1: Safe removals
- [ ] Batch 2: Token centralization
- [ ] Batch 3: Shared utilities extraction
- [ ] Batch 4: Naming cleanup
- [ ] Batch 5: Config cleanup
- [ ] Batch 6: Type safety (deferred)
- [ ] Batch 7: API consolidation (deferred)
- [ ] Batch 8: Test coverage (deferred)

---

## Completed Changes Log

| Date | Batch | Change | Commit |
|------|-------|--------|--------|
| 2026-03-16 | Batch 1 | Deleted `PremiumPaywall.tsx`, `PlayerCard.tsx`, empty `data/`, `hooks/` dirs | `5dbcc1b` |
| 2026-03-16 | Batch 2 | Deleted `pr_review.py`, `test-tags.js`, `Update.md`, `plan.md`, root `package.json`/`package-lock.json`, `.DS_Store` | `72ba4cd` |
| 2026-03-16 | Batch 3 | Removed unused `date-fns` dependency (zero imports) | `41a68fa` |
| 2026-03-16 | Batch 5 | Extracted `useToast()` hook, migrated 11 components (DL-2) | `81143c8` |
| 2026-03-16 | Batch 6 | Extracted `roleColor()` to `utils.ts`, removed 3 duplicates (DL-3) | `1afd65c` |
| 2026-03-16 | Batch 7 | Extracted `approvalStatusClasses()` + `approvalStatusTextColor()` to `utils.ts` (DL-4) | `499ca68` |
| 2026-03-16 | Batch 8 | Auth token centralization — 12 admin files migrated from `localStorage` to `useAuth().token` (AB-2) | `b1950c9` |
| 2026-03-16 | Batch 9 | Auth token centralization — 25 non-admin component files (AB-2) | `2b0006c` |
| 2026-03-16 | Batch 10 | Renamed `admin/CoachDashboard` → `AdminCoachView`, `coach/CoachDashboardRefactored` → `CoachDashboard` (NC-2, NC-4) | `94b996e` |
| 2026-03-16 | Batch 11 | Renamed `GameServiceTest2.java` → `GameServiceTest.java` (NC-1) | `2a3cdd7` |
| 2026-03-16 | Batch 12 | Added `ErrorBoundary.tsx`, wrapped App in `main.tsx` (FU-5) | `7c9ad59` |
| 2026-03-16 | Batch 13 | Config cleanup — verified DataSeeder guards, archived stale Expo doc (FU-13, DG-1) | `7cecbc4` |
| 2026-03-16 | Batch 14 | Type safety — 9 admin interfaces in `types.ts`, typed 3 admin components (TS-1) | `3df1ba6` |
| 2026-03-16 | Batch 14b-d | **API contract normalization** — rewrote `types.ts` camelCase-only, fixed ~110 snake_case refs across 24 files | `e25aaa6` |
| 2026-03-16 | Batch 15 | Remove 88 `any` types (227→139): catch→unknown+guards, icon→LucideIcon, team→Team, array callbacks typed | `ca1f59c` |
| 2026-03-16 | Batch 16 | Add 12 domain interfaces, remove 43 more `any` types (139→96): Payment*, Event*, TeamJoinRequest, etc. | `10dbedb` |
| 2026-03-16 | Batch 16b | Deep `any` removal: PlayerDashboard(22), DigitalPlayerCard(30→Player), apiService(17), AdminCoachView — total 227→48 (79%) | - |

---

## Follow-Up Items

1. **API documentation**: Consider adding SpringDoc/OpenAPI for auto-generated API docs
2. **Error boundary**: No React error boundary — application crashes are unhandled
3. **Bundle analysis**: `translations.ts` at 67KB may inflate bundle significantly; consider lazy loading
4. **Accessibility audit**: No a11y testing or ARIA attributes observed
5. **Security audit**: Rate limiting exists (`RateLimitFilter.java`) — verify configuration
6. **Performance**: Consider code-splitting for admin dashboard (lazy load admin components)
