# AGENTS Instructions

## Project Overview

- **Dtached**: Sports tournament management platform (players, teams, coaches, events)
- **Frontend**: React 19 + Vite 6 (SPA, client-side routing via `App.tsx`)
- **Backend**: Spring Boot 4.0.3 (Java 25) with Spring Security & JWT
- **Database**: PostgreSQL 16 with Spring Data JPA & Flyway migrations
- **Payments**: Stripe (registration, team payments)
- **Storage**: AWS S3 via Railway Bucket (player photos, team banners)
- **Deployment**: Docker Compose (local), Railway (production), nginx reverse proxy
- **Auth**: JWT tokens stored in `localStorage`, role-based access control
- **I18n**: Custom `LanguageContext` + `translations.ts` (French default, English)
- **Animations**: Motion (Framer Motion React)

## Rules Location

**All detailed rules are in `agents/steering/` directory** — reference with `#` when relevant:

| Category         | Files                                                    |
| ---------------- | -------------------------------------------------------- |
| **Code**         | `#code-standards`, `#error-handling`                     |
| **Architecture** | `#architecture-patterns`, `#frontend-agent`, `#backend-agent` |
| **UI/Design**    | `#ui-design-system`, `#design-tokens-usage`, `#brand-tone-voice` |
| **Testing**      | `#testing-standards`                                     |
| **Security**     | `#security-standards`                                    |
| **Performance**  | `#performance-requirements`                              |
| **DevOps**       | `#development-workflow`, `#ci-cd-deployment`             |
| **Git**          | `#repository-patterns`                                   |
| **Planning**     | `#PLANS`                                                 |

See `agents/steering/README.md` for the complete file index.

## Critical Rules (Always Apply)

### Code Quality

- **No `any` types** — define proper TypeScript interfaces (frontend)
- **No `console.log`** — use structured error handling (frontend still uses `console.error` sparingly)
- **No `System.out.println`** — use SLF4J / Logback (backend)
- **No hardcoded secrets** — use environment variables
- **No raw SQL in controllers** — use Spring Data JPA repositories
- **No business logic in controllers** — keep it in services (backend)
- **Use MapStruct for DTO mapping** — not manual entity-to-DTO conversion

### Frontend (React + Vite SPA)

```typescript
// ✅ CORRECT — fetch data via API service
import { API_URL } from './lib/api';

const res = await fetch(`${API_URL}/teams?type=${tournamentType}`);
const teams: TeamStandings[] = await res.json();

// ✅ CORRECT — typed interfaces in types.ts
export interface Player {
  id: number;
  name: string;
  team_name: string;
  // ...
}

// ❌ WRONG — untyped API calls
const data: any = await fetch('/api/teams').then(r => r.json());
```

### Backend (Spring Boot)

```java
// ✅ CORRECT — Controller → Service → Repository
@RestController
@RequestMapping("/api/teams")
public class TeamController {
    private final TeamService teamService;

    @GetMapping
    public ResponseEntity<List<TeamDTO>> getTeams(@RequestParam String type) {
        return ResponseEntity.ok(teamService.getTeamsByType(type));
    }
}

// ❌ WRONG — business logic in controller
@GetMapping
public List<Team> getTeams() {
    return teamRepository.findAll().stream()
        .filter(t -> t.isActive()).collect(Collectors.toList());
}
```

## Key Directories

```
frontend/                              # React + Vite SPA
  src/
    App.tsx                            # Main app (routing, state, page switching)
    main.tsx                           # React entry point
    types.ts                           # TypeScript interfaces (Player, Team, Game, etc.)
    index.css                          # Tailwind v4 + custom theme
    components/
      admin/                           # Admin panel components
      coach/                           # Coach dashboard, tabs
      game/                            # Game/match components
      layout/                          # Header, Footer, LanguagePicker
      pages/                           # Page components (Home, Login, Dashboard, etc.)
      player/                          # Player card, profile modal
      registration/                    # Registration flow components
      shared/                          # Shared UI components
      team/                            # Team modal, team components
    lib/
      api.ts                           # API_URL constant, fetchTournamentData(), uploadImage()
      apiService.ts                    # Authenticated API service (CRUD operations)
      AuthContext.tsx                   # JWT auth context (login, logout, token management)
      LanguageContext.tsx               # i18n context (fr/en, t() function)
      translations.ts                  # All translation strings (fr + en)
      useFeatureFlags.ts               # Feature flags hook (fetches from backend)
      tax.ts                           # Tax calculation utilities
      utils.ts                         # General utilities
    data/                              # Static data files
    hooks/                             # Custom React hooks
    test/                              # Test files
backend/                               # Spring Boot 4.0.3
  src/main/java/com/dtached/dtached/
    config/                            # CORS, app config
    controller/                        # REST controllers
    dto/                               # Request/response DTOs
    mapper/                            # MapStruct mappers
    model/                             # JPA entities
      enums/                           # Enum types
    repository/                        # JPA repositories
    security/                          # JWT filter, SecurityConfig, auth components
    service/                           # Business logic
    util/                              # Utility classes
  src/main/resources/
    db/migration/                      # Flyway SQL migrations (V1__, V2__, etc.)
```

## Quick Commands

```bash
# Frontend
cd frontend && npm install              # Install dependencies
cd frontend && npm run dev              # Start Vite dev server (port 5173)
cd frontend && npm run build            # Build for production
cd frontend && npm run lint             # TypeScript type check
cd frontend && npm test                 # Run Vitest tests

# Backend
cd backend && ./mvnw spring-boot:run    # Start Spring Boot (port 8080)
cd backend && ./mvnw test               # Run tests

# Docker (full stack)
docker-compose up -d                    # Start db + backend + frontend
docker-compose down                     # Stop all services
docker-compose logs -f backend          # Tail backend logs

# Production
docker-compose -f docker-compose.prod.yml up -d   # Production deployment
./deploy.sh                             # Full deploy script
```

## Git Conventions

- **Branches**: `feature/<name>`, `fix/<name>`, `hotfix/<name>`, `chore/<name>`
- **Commits**: `feat:`, `fix:`, `chore:`, `refactor:`, `test:`, `docs:`
- **PRs**: `[Feature/Fix/Hotfix] Short description`

## File Structure

```
/frontend         # React + Vite SPA
/backend          # Spring Boot API
/docs             # Documentation
/certbot          # SSL certificate config
```

**Frontend calls backend REST API** — the frontend is a pure SPA served by nginx, backend is separate.
