```
    ██████╗ ████████╗ █████╗  ██████╗██╗  ██╗███████╗██████╗
    ██╔══██╗╚══██╔══╝██╔══██╗██╔════╝██║  ██║██╔════╝██╔══██╗
    ██║  ██║   ██║   ███████║██║     ███████║█████╗  ██║  ██║
    ██║  ██║   ██║   ██╔══██║██║     ██╔══██║██╔══╝  ██║  ██║
    ██████╔╝   ██║   ██║  ██║╚██████╗██║  ██║███████╗██████╔╝
    ╚═════╝    ╚═╝   ╚═╝  ╚═╝ ╚═════╝╚═╝  ╚═╝╚══════╝╚═════╝
```

**Sports league management platform for 7v7 flag football tournaments across Canada.**

`~107K lines` | `~627 source files` | `React 19 + Spring Boot 4` | `PostgreSQL 16` | `Railway`

---

## Tech Stack

| Layer | Technology | Version |
|-------|-----------|---------|
| Frontend | React + TypeScript | 19.0 / 5.8 |
| Build | Vite | 6.2 |
| Styling | Tailwind CSS | 4.1 |
| Animation | Motion (Framer) / GSAP / Lenis | 12.23 / 3.15 / 1.3 |
| 3D / Visuals | Three.js + React-Three-Fiber + drei | 0.184 / 9.6 / 10.7 |
| Charts | Recharts | 3.8 |
| Backend | Spring Boot | 4.0.3 |
| Language | Java | 25 |
| Database | PostgreSQL | 16 |
| Migrations | Flyway | 71 migrations (V72 latest) |
| Auth | JWT + WebAuthn + Google OAuth | JJWT 0.12.6 |
| Payments | Stripe | Checkout Sessions |
| eSignature | DocuSign | JWT auth |
| Email | Postmark | Outbound + Broadcast |
| Storage | AWS S3 (Railway Bucket) | — |
| Testing | Vitest / JUnit 5 + Mockito | 4.1 / — |
| CI/CD | GitHub Actions | Java 25 / Node 22 |
| Hosting | Railway | Auto-deploy from main |

---

## Architecture

```
dtached/
├── frontend/                 React 19 SPA (Vite)
│   ├── src/
│   │   ├── components/
│   │   │   ├── admin/        Admin dashboard (31 components)
│   │   │   ├── coach/        Coach dashboard (14 components)
│   │   │   ├── player/       Player dashboard (15 components)
│   │   │   ├── pages/        Page-level routes (31 pages)
│   │   │   ├── game/         Game/tournament UI
│   │   │   ├── team/         Team-related UI
│   │   │   ├── layout/       Header, footer, nav
│   │   │   └── shared/       Shared UI primitives
│   │   ├── hooks/            Custom hooks (useAsyncData, useToast, etc.)
│   │   ├── lib/              Core utilities
│   │   │   ├── api.ts          Re-export facade
│   │   │   ├── api/            Domain-split API client (~1,079 LOC across
│   │   │   │                   admin, auth, cache, client, event, media,
│   │   │   │                   notification, payment, player, team)
│   │   │   │                   client.ts owns request(), 401→refresh mutex,
│   │   │   │                   error formatting
│   │   │   ├── translations/   Bilingual strings (FR/EN) — 12 modules
│   │   │   │                   (admin, auth, coach, common, contact, events,
│   │   │   │                   home, onboarding, player, reg, staff, index)
│   │   │   ├── AuthContext.tsx Auth state + token refresh mutex
│   │   │   ├── storage.ts      Centralized localStorage abstraction
│   │   │   ├── useFeatureFlags.ts  Feature flag hook
│   │   │   └── utils.ts        Tailwind helpers, formatters
│   │   ├── lib/__tests__/    Vitest unit tests for lib
│   │   └── test/             Vitest component test suites
│   └── vite.config.ts
│
├── backend/                  Spring Boot 4 API — package-by-feature
│   ├── src/main/java/com/dtached/
│   │   ├── admin/            Admin tooling
│   │   ├── audit/            Audit log (best-effort observability)
│   │   ├── auth/             JWT, WebAuthn, Google OAuth
│   │   ├── coach/            Coach domain
│   │   ├── event/            Tournaments & events
│   │   ├── media/            S3 uploads, gallery
│   │   ├── notification/     Email dispatch, broadcasts
│   │   ├── payment/          Stripe checkout + webhooks
│   │   ├── platform/         Platform settings, feature flags
│   │   ├── player/           Player domain — layout used by every feature:
│   │   │   ├── api/            controller/ · request/ · response/
│   │   │   ├── application/    service/ — business logic
│   │   │   ├── domain/         entity/ · enums/ · event/
│   │   │   └── infrastructure/ mapper/ (MapStruct) · repository/ (Spring Data)
│   │   ├── registration/     Player/team registration flows
│   │   ├── shared/           Cross-cutting (util, shared domain)
│   │   ├── team/             Team domain
│   │   └── config/           Security, CORS, cache, exception handling
│   │                         Totals: 32 controllers · 53 services · 37 entities
│   │                                 · 48 request DTOs · 35 repositories
│   └── src/main/resources/
│       ├── db/migration/     71 Flyway SQL migrations (V1–V72)
│       └── emails/           16 HTML email templates
│
├── docs/                     CHANGELOG + DESIGN_TOKENS
├── .github/workflows/        CI + deploy pipelines
└── docker-compose.yml        Local development stack
```

---

## Getting Started

### Option A: Docker (Recommended)

```bash
# Clone and configure
cp .env.example .env
# Edit .env — set DB_PASSWORD, JWT_SECRET

# Start everything
docker-compose up --build

# Access
# Frontend:  http://localhost:3000
# API:       http://localhost:8080/api
# Swagger:   http://localhost:8080/swagger-ui/index.html
# Health:    http://localhost:8080/actuator/health
```

### Option B: Local Development

```bash
# Backend (uses H2 in-memory database)
cd backend
mvn spring-boot:run -Dspring.profiles.active=dev
# → http://localhost:8080
# → H2 Console: http://localhost:8080/h2-console

# Frontend (separate terminal)
cd frontend
npm install
npm run dev
# → http://localhost:5173
```

---

## Environment Variables

| Variable | Description | Required | Default |
|----------|-------------|----------|---------|
| `DB_PASSWORD` | PostgreSQL password | Docker only | — |
| `JWT_SECRET` | JWT signing key (min 256 bits) | Yes | — |
| `SPRING_PROFILES_ACTIVE` | `dev` / `docker` / `test` | No | `dev` |
| `STRIPE_SECRET_KEY` | Stripe API key | Payments | `sk_test_placeholder` |
| `STRIPE_WEBHOOK_SECRET` | Stripe webhook signing | Payments | `whsec_placeholder` |
| `POSTMARK_API_KEY` | Postmark email key | Emails | — |
| `DOCUSIGN_CLIENT_ID` | DocuSign integration ID | Waivers | — |
| `DOCUSIGN_PRIVATE_KEY` | DocuSign RSA key (base64) | Waivers | — |
| `AWS_ACCESS_KEY_ID` | S3 storage access | Uploads | — |
| `AWS_SECRET_ACCESS_KEY` | S3 storage secret | Uploads | — |
| `S3_BUCKET_NAME` | S3 bucket name | Uploads | — |
| `VITE_API_URL` | Backend URL for frontend | Frontend | `http://localhost:8080/api` |

---

## Development Workflow

### Branching

```
main        ← production (auto-deploys to Railway)
dev         ← integration branch
staging     ← pre-production testing
feature/*   ← feature branches (from main)
fix/*       ← bug fixes (from main)
refactor/*  ← tech debt (from main)
```

### Process

1. Create GitHub Issue before starting work
2. Branch from `main`: `git checkout -b fix/184-token-refresh`
3. Granular commits — one feature/fix per commit
4. Push + create PR referencing issue: `Closes #184`
5. CI must pass (backend build + frontend lint/test)
6. Merge to main → auto-deploy to Railway

### Commit Convention

```
type: short description

Longer explanation if needed.

Closes #ISSUE_NUMBER

Co-Authored-By: ...
```

Types: `feat`, `fix`, `refactor`, `security`, `perf`, `chore`, `docs`

---

## Feature Flags

Managed via `PlatformSetting` table, consumed by `useFeatureFlags()` hook.

| Flag | Controls |
|------|----------|
| `standings` | Standings page content |
| `schedule` | Schedule page content |
| `mediaGallery` | Media/photo gallery |
| `livestream` | Livestream integration |
| `events` | Events & tournaments |
| `navLeaderboard` | Leaderboard nav link |
| `navStandings` | Standings nav link |
| `navSchedule` | Schedule nav link |
| `navMedia` | Media nav link |
| `navLivestream` | Livestream nav link |
| `navEvents` | Events nav link |
| `tournamentToggle` | Admin tournament type toggle |

Flags refresh every 5 minutes + on tab visibility change. Defaults to `false`.

Toggle via admin Settings page or directly in `platform_settings` table.

---

## Database

**Engine:** PostgreSQL 16 (prod) / H2 (local dev)
**Migrations:** Flyway, 71 SQL files in `backend/src/main/resources/db/migration/` (latest `V72`)

### Adding a Migration

```bash
# Create new migration file
touch backend/src/main/resources/db/migration/V73__describe_change.sql

# Write SQL
echo "ALTER TABLE players ADD COLUMN new_field VARCHAR(100);" > V73__describe_change.sql

# Flyway runs automatically on app startup
```

### Key Patterns
- **Soft deletes**: `deleted_at` column on User, Player, Team, TournamentEvent
- **`@SQLRestriction("deleted_at IS NULL")`** on entities — auto-filters queries
- **`@EqualsAndHashCode(of = "id")`** on all entities — safe collection behavior

---

## Testing

### Backend

```bash
cd backend

# Full test suite (1,500+ @Test methods)
mvn test

# Specific test class
mvn test -Dtest="PaymentControllerTest"

# Compile check only
mvn compile -q
```

### Frontend

```bash
cd frontend

# Full test suite
npm test              # or: npx vitest run

# Specific test file
npx vitest run src/test/LoginPage.test.tsx

# Type check
npx tsc --noEmit

# Lint
npm run lint
```

---

## CI/CD Pipeline

```
Push/PR → GitHub Actions
           ├── Backend:  Java 25 + Maven build + test
           └── Frontend: Node 22 + build + lint + test
                         ↓
                    CI Gate (both must pass)
                         ↓
              Push to main → Railway auto-deploy
```

- **Dev/staging PRs**: cancel-in-progress enabled
- **Production deploys**: never cancel mid-flight
- **Railway**: auto-deploys from `main` branch

---

## API Documentation

- **Swagger UI**: `http://localhost:8080/swagger-ui/index.html` (admin-only in production)
- **API client**: All endpoints grouped by domain under [`frontend/src/lib/api/`](frontend/src/lib/api) — facade re-exports live in [`frontend/src/lib/api.ts`](frontend/src/lib/api.ts)

---

## Design System

- **Tokens**: [`docs/DESIGN_TOKENS.md`](docs/DESIGN_TOKENS.md)
- **Theme**: Dark-first (`bg-zinc-950`, `text-white`)
- **Glass-morphism**: `bg-zinc-900/40 backdrop-blur-sm border border-zinc-800/50`
- **Athletic typography**: `font-black uppercase italic tracking-tighter`
- **Accent**: Yellow (`yellow-500`) for CTAs and highlights
- **Mobile-first**: Design for phones, enhance for desktop (`lg:` breakpoint for sidebar)
- **Animations**: Motion library with staggered entrances, `AnimatePresence` for transitions
- **Icons**: Lucide React

---

## Key Architecture Decisions

| Decision | Why |
|----------|-----|
| **Package-by-feature backend** | Each feature (`player`, `team`, `event`, …) owns its `api/` (controllers + request/response DTOs), `application/service`, `domain/{entity,enums,event}`, and `infrastructure/{mapper,repository}`. Enforces module boundaries; cross-feature access goes through `api` only. |
| **Domain-split API client** | [`frontend/src/lib/api/`](frontend/src/lib/api) — one file per domain (admin, auth, event, media, payment, player, team, …). `client.ts` owns the single `request()` function handling auth headers, 401→refresh→retry mutex, and error formatting. |
| **Token refresh mutex** | `setRefreshHandler()` in `api/client.ts` delegates to AuthContext. Only one refresh in flight at a time — prevents race conditions. |
| **StorageService** | Centralized localStorage abstraction (`storage.ts`). Prepares for React Native AsyncStorage migration. |
| **Request DTOs with @Valid** | 48 typed request DTOs under `{feature}/api/request/` replace raw `Map<String, Object>`. Jakarta validation catches bad input at controller entry. |
| **Service layer splits** | 53 services after repeated extractions (e.g. PaymentService 868→573, EventService 513→225). Each service has a single responsibility. |
| **Soft deletes** | `@SQLRestriction` on 4 core entities. Queries auto-filter deleted records. |
| **Feature flags** | `useFeatureFlags()` hook with 5-min cache + visibility-change refresh. Graceful degradation to defaults. |
| **Bilingual** | French-first with English toggle. Strings split across [`frontend/src/lib/translations/`](frontend/src/lib/translations) (12 modules: admin, auth, coach, common, contact, events, home, onboarding, player, reg, staff, index) consumed via `useLanguage()` context. |

---

## Team Conventions

- **Granular commits** — one logical change per commit. Enables easy rollback.
- **Issues first** — create GitHub issue before writing code. PRs reference `Closes #XX`.
- **Mobile-first** — design for phones. Desktop gets sidebar at `lg:` breakpoint.
- **No pills/chips** — use inline text for stats, not bordered pill components.
- **No green left-border** — use subtle bg tints or status icons for card accents.
- **Translations required** — add keys to the matching module under `frontend/src/lib/translations/` before using `t()`. The function returns the raw key when missing (truthy), so `||` fallbacks don't work.
- **Google OAuth users skip email verification** — already verified by Google.
- **All player profile fields compulsory** — 5-step wizard during onboarding.

---

## Useful Commands

```bash
# ── Build & Run ──────────────────────────────
docker-compose up --build              # Start everything
mvn spring-boot:run -Dspring.profiles.active=dev  # Backend only (H2)
npm run dev                            # Frontend only (Vite)

# ── Verify ───────────────────────────────────
mvn compile -q                         # Backend compile check
npx tsc --noEmit                       # Frontend type check
npm run lint                           # Frontend lint (tsc + eslint)
mvn test                               # Backend tests (1,500+ @Test methods)
npm test                               # Frontend tests (Vitest)

# ── Database ─────────────────────────────────
# Migrations auto-run on startup
# H2 Console (dev): http://localhost:8080/h2-console

# ── Git ──────────────────────────────────────
git checkout -b fix/XXX-description origin/main
gh pr create --title "fix: ..." --body "Closes #XXX"
gh pr merge --merge --delete-branch

# ── Project Stats ────────────────────────────
find frontend/src -name "*.tsx" -o -name "*.ts" | wc -l  # Frontend files (~203)
find backend/src/main/java -name "*.java" | wc -l        # Backend files (~424)
wc -l frontend/src/lib/api/*.ts                          # API client (per domain)
ls backend/src/main/resources/db/migration/ | wc -l      # Migration count
```

---

## Documentation

**In repo** (code-dependent):

| Document | What's Inside |
|----------|---------------|
| [`docs/CHANGELOG.md`](docs/CHANGELOG.md) | Production release notes |
| [`docs/DESIGN_TOKENS.md`](docs/DESIGN_TOKENS.md) | Visual design system reference |
| [`AGENTS.md`](AGENTS.md) | AI agent integration guidelines |

**In Confluence** ([dtached.atlassian.net/wiki](https://dtached.atlassian.net/wiki/spaces/SD)):

API Reference, Security Roadmap, Hardening Audit, Multi-Team Architecture, Flow Audit, Work Log, Component Docs

---

<p align="center">
  <b>Built for Canadian 7v7 flag football.</b><br>
  <i>Players. Coaches. Tournaments. One platform.</i>
</p>
