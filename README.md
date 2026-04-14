```
    ██████╗ ████████╗ █████╗  ██████╗██╗  ██╗███████╗██████╗
    ██╔══██╗╚══██╔══╝██╔══██╗██╔════╝██║  ██║██╔════╝██╔══██╗
    ██║  ██║   ██║   ███████║██║     ███████║█████╗  ██║  ██║
    ██║  ██║   ██║   ██╔══██║██║     ██╔══██║██╔══╝  ██║  ██║
    ██████╔╝   ██║   ██║  ██║╚██████╗██║  ██║███████╗██████╔╝
    ╚═════╝    ╚═╝   ╚═╝  ╚═╝ ╚═════╝╚═╝  ╚═╝╚══════╝╚═════╝
```

**Sports league management platform for 7v7 flag football tournaments across Canada.**

`67K lines` | `510 files` | `React 19 + Spring Boot 4` | `PostgreSQL 16` | `Railway`

---

## Tech Stack

| Layer | Technology | Version |
|-------|-----------|---------|
| Frontend | React + TypeScript | 19.0 / 5.8 |
| Build | Vite | 6.2 |
| Styling | Tailwind CSS | 4.1 |
| Animations | Motion (Framer) | latest |
| Backend | Spring Boot | 4.0.3 |
| Language | Java | 25 |
| Database | PostgreSQL | 16 |
| Migrations | Flyway | 60 migrations |
| Auth | JWT + WebAuthn + Google OAuth | JJWT 0.12.6 |
| Payments | Stripe | Checkout Sessions |
| eSignature | DocuSign | JWT auth |
| Email | Postmark | Outbound + Broadcast |
| Storage | AWS S3 (Railway Bucket) | — |
| CI/CD | GitHub Actions | Java 25 / Node 22 |
| Hosting | Railway | Auto-deploy from main |

---

## Architecture

```
dtached/
├── frontend/                 React 19 SPA (Vite)
│   ├── src/
│   │   ├── components/
│   │   │   ├── admin/        Admin dashboard (17 components)
│   │   │   ├── coach/        Coach dashboard (13 components)
│   │   │   ├── player/       Player dashboard (8 components)
│   │   │   ├── pages/        Page-level routes (15 pages)
│   │   │   ├── shared/       Shared components
│   │   │   ├── layout/       Header, footer, nav
│   │   │   └── team/         Team-related UI
│   │   ├── hooks/            Custom hooks (useAsyncData, useToast, etc.)
│   │   ├── lib/              Core utilities
│   │   │   ├── apiService.ts   Centralized API client (680+ lines, 100+ endpoints)
│   │   │   ├── AuthContext.tsx  Auth state + token refresh mutex
│   │   │   ├── storage.ts      Centralized localStorage abstraction
│   │   │   ├── translations.ts Bilingual strings (FR/EN)
│   │   │   └── utils.ts        Tailwind helpers, formatters
│   │   └── test/             Vitest test suites
│   └── vite.config.ts
│
├── backend/                  Spring Boot 4 API
│   ├── src/main/java/.../
│   │   ├── controller/       34 REST controllers
│   │   ├── service/          36 business logic services
│   │   ├── model/            38 JPA entities
│   │   ├── dto/              46 data transfer objects
│   │   │   └── request/      19 validated request DTOs (@Valid)
│   │   ├── repository/       37 Spring Data repositories
│   │   ├── config/           Security, CORS, cache, exception handling
│   │   ├── security/         JWT filter, rate limiting
│   │   └── mapper/           MapStruct entity-to-DTO mappers
│   └── src/main/resources/
│       ├── db/migration/     60 Flyway SQL migrations (V1–V60)
│       └── templates/        11 HTML email templates
│
├── docs/                     Developer documentation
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
**Migrations:** Flyway, 60 SQL files in `backend/src/main/resources/db/migration/`

### Adding a Migration

```bash
# Create new migration file
touch backend/src/main/resources/db/migration/V61__describe_change.sql

# Write SQL
echo "ALTER TABLE players ADD COLUMN new_field VARCHAR(100);" > V61__describe_change.sql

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

# Full test suite (422 tests)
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
- **Full reference**: [`docs/API_REFERENCE.md`](docs/API_REFERENCE.md)
- **API client**: All endpoints centralized in `frontend/src/lib/apiService.ts`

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
| **Centralized apiService** | Single `request()` function handles auth headers, 401→refresh→retry mutex, error formatting. 100+ endpoint methods. |
| **Token refresh mutex** | `setRefreshHandler()` in apiService delegates to AuthContext. Only one refresh at a time — prevents race conditions. |
| **StorageService** | Centralized localStorage abstraction (`storage.ts`). Prepares for React Native AsyncStorage migration. |
| **Request DTOs with @Valid** | 19 typed request DTOs replace raw `Map<String, Object>`. Jakarta validation catches bad input at controller entry. |
| **Service layer splits** | PaymentService (868→573), EventService (513→225). Each service has single responsibility. |
| **Soft deletes** | `@SQLRestriction` on 4 core entities. Queries auto-filter deleted records. |
| **Feature flags** | `useFeatureFlags()` hook with 5-min cache + visibility-change refresh. Graceful degradation to defaults. |
| **Bilingual** | French-first with English toggle. Custom `translations.ts` with `useLanguage()` context. |

---

## Team Conventions

- **Granular commits** — one logical change per commit. Enables easy rollback.
- **Issues first** — create GitHub issue before writing code. PRs reference `Closes #XX`.
- **Mobile-first** — design for phones. Desktop gets sidebar at `lg:` breakpoint.
- **No pills/chips** — use inline text for stats, not bordered pill components.
- **No green left-border** — use subtle bg tints or status icons for card accents.
- **Translations required** — add keys to `translations.ts` before using `t()`. The function returns the raw key when missing (truthy), so `||` fallbacks don't work.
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
npm run lint                           # Frontend lint
mvn test                               # Backend tests (422)
npm test                               # Frontend tests

# ── Database ─────────────────────────────────
# Migrations auto-run on startup
# H2 Console (dev): http://localhost:8080/h2-console

# ── Git ──────────────────────────────────────
git checkout -b fix/XXX-description origin/main
gh pr create --title "fix: ..." --body "Closes #XXX"
gh pr merge --merge --delete-branch

# ── Project Stats ────────────────────────────
find frontend/src -name "*.tsx" -o -name "*.ts" | wc -l  # Frontend files
find backend/src -name "*.java" | wc -l                   # Backend files
wc -l frontend/src/lib/apiService.ts                      # API endpoints
```

---

## Documentation Index

| Document | What's Inside |
|----------|---------------|
| [`docs/API_REFERENCE.md`](docs/API_REFERENCE.md) | Full REST API endpoint catalog |
| [`docs/CHANGELOG.md`](docs/CHANGELOG.md) | Production release notes |
| [`docs/DESIGN_TOKENS.md`](docs/DESIGN_TOKENS.md) | Visual design system reference |
| [`docs/FLOW_AUDIT.md`](docs/FLOW_AUDIT.md) | Web-to-Expo sharing matrix |
| [`docs/HARDENING_AUDIT_v1.1.0.md`](docs/HARDENING_AUDIT_v1.1.0.md) | Security audit findings |
| [`docs/MULTI_TEAM_ARCHITECTURE.md`](docs/MULTI_TEAM_ARCHITECTURE.md) | Multi-team coach architecture |
| [`docs/SECURITY_ROADMAP.md`](docs/SECURITY_ROADMAP.md) | Security improvement plan |
| [`docs/WORK_LOG.md`](docs/WORK_LOG.md) | Development work log |
| [`AGENTS.md`](AGENTS.md) | AI agent integration guidelines |

---

<p align="center">
  <b>Built for Canadian 7v7 flag football.</b><br>
  <i>Players. Coaches. Tournaments. One platform.</i>
</p>
