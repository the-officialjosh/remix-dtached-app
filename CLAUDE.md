# Claude Code Instructions

Project context and working rules for any AI agent on this codebase.

## Project

**Dtached** — Sports tournament management platform for 7v7 flag football (Canada).
React 19 SPA + Spring Boot 4 API on PostgreSQL. Full stack. Private in-house repo.

See [`README.md`](README.md) for setup, tech stack, and architecture.

## Working Rules

### Workflow
- **Issues first.** Create a GitHub issue before starting work. Every bug/feature/refactor = its own issue. PRs must reference it (`Closes #XX`).
- **Granular commits.** One logical change per commit. Do not batch multiple features into one commit.
- **Wait between merges.** ~60s gap — CI concurrency groups cancel runs.
- **Verify branch exists before pushing.** User merges PRs immediately.

### Code Quality
- **No `any` types** — use proper interfaces or `unknown` with narrowing.
- **No hardcoded user-facing strings** — wrap in `t()` and add key to the right `translations/*.ts` module.
- **No raw `fetch()`** in components — use `api.*` from `frontend/src/lib/apiService.ts`.
- **No `console.log`** in committed code — use `console.warn`/`console.error` sparingly.
- **No `System.out.println`** (backend) — use SLF4J (`@Slf4j`).
- **No business logic in controllers** — thin controllers, fat services.
- **No raw `Map<String, Object>` @RequestBody** — use validated DTOs from `dto/request/`.
- **MapStruct for DTO mapping**, not manual conversion.

### Backend Patterns
- Controller → Service → Repository (strict layering).
- `@Valid @RequestBody` on every mutating endpoint.
- `@PreAuthorize` on protected endpoints (or class-level for admin controllers).
- `@EqualsAndHashCode(of = "id")` on every JPA entity.
- Soft delete via `@SQLRestriction("deleted_at IS NULL")` on core entities.
- `@Transactional` on service methods that mutate multiple entities.
- Audit-log inserts are best-effort observability — wrap persistence in try/catch so audit failures never roll back the caller's transaction.
- `@DataJpaTest` slice test for every custom `@Query` (JPQL or native). Seed entities via `TestEntityManager`; assert JOIN FETCH hydration with `org.hibernate.Hibernate.isInitialized(entity.getAssoc())` — NOT by reading the association value, because `@DataJpaTest` keeps the transaction/session open and lazy reads are transparently resolved, masking a dropped `JOIN FETCH`. Disable Flyway per-class via `@TestPropertySource(properties = {"spring.flyway.enabled=false", "spring.jpa.hibernate.ddl-auto=create-drop"})` — PostgreSQL-only migrations won't run on H2. Canonical example: [`EventRegistrationRepositoryTest`](backend/src/test/java/com/dtached/repository/EventRegistrationRepositoryTest.java).

### Frontend Patterns
- State lives in parent components; children get props + callbacks.
- Custom hooks for repeated patterns (`useAsyncData`, `useAutoReset`, `useToast`, `useFilteredList`, `useStepNavigation`).
- Glass-morphism: `bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50`.
- Athletic headings: `font-black uppercase italic tracking-tighter`.
- Mobile-first; desktop is the enhancement at `lg:` breakpoint.
- Shared UI in `components/shared/` (LoadingSpinner, ErrorBanner, EmptyState, Modal, TabBar, StatCard, MetricCard).

### UX Preferences
- **No pills/chips** for stats — use plain inline text.
- **No green left-border accents** on cards — use subtle bg tints or status icons.
- **Player card** is a flex item — premium, screenshot-worthy, shareable.
- **Google OAuth users skip email verification** — already verified by Google.
- **Player profile fields are compulsory** — 5-step wizard during onboarding.

## Commit Style

```
type: short description

Longer explanation if needed.

Closes #ISSUE

Co-Authored-By: ...
```

Types: `feat`, `fix`, `refactor`, `perf`, `security`, `chore`, `docs`, `test`

Branches: `fix/<num>-desc`, `refactor/<num>-desc`, `feat/<num>-desc`, `chore/<desc>`, `docs/<desc>`.

## Translation System

- Keys in `frontend/src/lib/translations/{admin,coach,player,events,auth,contact,home,onboarding,reg,staff,common}.ts`.
- `t('namespace.key')` — FR default, EN fallback.
- Missing keys produce dev console warning + derived English fallback (never raw keys in UI).

## Testing

- Frontend: Vitest in `frontend/src/test/` (components) + `frontend/src/lib/__tests__/` (lib units).
- Backend: JUnit 5 + Mockito in `backend/src/test/java/` (420+ tests).
- **Vet tests before every CI push.** Run the full relevant suites locally before `git push`:
  - Frontend: `cd frontend && npx tsc --noEmit && npm test -- --run`
  - Backend: `cd backend && ./mvnw -q test`
  - When a shared type (DTO, enum, response) gains a required field, grep every fixture that constructs it and update them in the same commit — the tsc gate will fail CI otherwise.
- **Wave-2+ commits (`feat/tournament-v2`).** Run both gates above per commit, not per push — the staging branch rejects half-green commits. The backend gate includes `ForbiddenFeaturesTest` (master plan §10), which walks `backend/src/main` and `frontend/src` and fails on any word-boundary, case-insensitive match of `bet | odds | gambling | sportsbook | casino | wager | ai auto-tag | ai auto-clip | auto-clip`. Legitimate hits must be reworded at the source — no allowlist.

## Deployment

Railway auto-deploys from `main` on every merge. No manual deploy step.
