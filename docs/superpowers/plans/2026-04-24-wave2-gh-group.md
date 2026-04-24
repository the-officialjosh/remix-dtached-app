# Wave 2 G/H-group Implementation Plan

> **For agentic workers:** use superpowers:executing-plans, commit per issue, push per commit. Work on branch `feat/wave2-gh-group` off `main`; downstream session rebases/cherry-picks onto `feat/tournament-v2` (staging PR #888).

**Goal:** Ship 4 backend features (with thin frontend for G.7 admin editor) covering polymorphic media tagging, livestream links, player check-in QR, and an eligibility rules engine.

**Architecture:** Hexagonal (api/application/domain/infrastructure/port) under `com.dtached.<module>`. Reuse existing `media` and `registration` packages; add `com.dtached.checkin` for H.1; `com.dtached.eligibility` (sub-package of `registration`) for H.10.

**Tech stack:** Spring Boot 4, JPA/Hibernate, Flyway PostgreSQL, Lombok `@SuperBuilder`, MapStruct, JUnit 5 + Mockito + `@DataJpaTest` slice tests. Frontend: React 19 + Vite.

**Migration numbers (feat/tournament-v2 reserves V82–V90):**
- V91 — media_tag (issue #793)
- V92 — livestreams (issue #800)
- V93 — player_event_qr (issue #779)
- V94 — (eligibility: no schema; reserved if needed)

If rebase onto `feat/tournament-v2` reveals collisions, bump the whole block (e.g. V95–V98) in one commit.

---

## Issue #793 — G.2: Polymorphic `media_tag` table

**Rationale:** One tags table serves event/team/player/game/division without 5 separate join tables or a multi-column FK.

**Files:**
- Create: `backend/src/main/resources/db/migration/V91__media_tag.sql`
- Create: `backend/src/main/java/com/dtached/media/domain/entity/MediaTag.java`
- Create: `backend/src/main/java/com/dtached/media/domain/entity/MediaTagEntityType.java` (enum: EVENT, TEAM, PLAYER, GAME, DIVISION)
- Create: `backend/src/main/java/com/dtached/media/infrastructure/repository/MediaTagRepository.java`
- Create: `backend/src/main/java/com/dtached/media/application/service/MediaTagService.java`
- Create: `backend/src/main/java/com/dtached/media/api/controller/MediaTagController.java`
- Create: `backend/src/main/java/com/dtached/media/api/dto/request/CreateMediaTagRequest.java`
- Create: `backend/src/main/java/com/dtached/media/api/dto/response/MediaTagResponse.java`
- Create: `backend/src/test/java/com/dtached/media/infrastructure/repository/MediaTagRepositoryTest.java`
- Create: `backend/src/test/java/com/dtached/media/application/service/MediaTagServiceTest.java`

**Schema (V91):**
```sql
CREATE TABLE media_tags (
  id            BIGSERIAL PRIMARY KEY,
  media_id      BIGINT NOT NULL REFERENCES media(id) ON DELETE CASCADE,
  entity_type   VARCHAR(32) NOT NULL,
  entity_id     BIGINT NOT NULL,
  created_at    TIMESTAMP NOT NULL DEFAULT NOW(),
  CONSTRAINT media_tag_entity_type_chk
    CHECK (entity_type IN ('EVENT','TEAM','PLAYER','GAME','DIVISION')),
  CONSTRAINT media_tag_unique UNIQUE (media_id, entity_type, entity_id)
);
CREATE INDEX idx_media_tag_entity ON media_tags(entity_type, entity_id);
CREATE INDEX idx_media_tag_media ON media_tags(media_id);
```

**Repository queries (all with `@DataJpaTest` slice tests):**
- `findByMediaId(Long mediaId)`
- `findByEntityTypeAndEntityId(MediaTagEntityType, Long)` — returns tags; used to list media for an entity via JOIN on media_id
- `existsByMediaIdAndEntityTypeAndEntityId(...)` — for idempotent create
- Custom `@Query`: `findMediaByEntity(type, id)` — JPQL `SELECT m FROM Media m JOIN MediaTag t ON t.mediaId = m.id WHERE t.entityType=:t AND t.entityId=:i`

**Endpoints (all `/api/admin/media/tags`, `@PreAuthorize("hasRole('ADMIN')")`):**
- `POST /api/admin/media/tags` — body: `{mediaId, entityType, entityId}` → `MediaTagResponse`
- `DELETE /api/admin/media/tags/{id}`
- `GET /api/admin/media/tags?mediaId=...` / `?entityType=...&entityId=...`

**Commit:** `feat(#793): polymorphic media_tag table + admin CRUD`

---

## Issue #800 — G.7: Livestream entity + admin editor

**Rationale:** Per-game or per-event livestream URLs across YouTube/Twitch/Vimeo/custom, admin-managed.

**Files (backend):**
- Create: `backend/src/main/resources/db/migration/V92__livestreams.sql`
- Create: `backend/src/main/java/com/dtached/media/domain/entity/Livestream.java`
- Create: `backend/src/main/java/com/dtached/media/domain/entity/LivestreamProvider.java` (enum)
- Create: `backend/src/main/java/com/dtached/media/infrastructure/repository/LivestreamRepository.java`
- Create: `backend/src/main/java/com/dtached/media/application/service/LivestreamService.java`
- Create: `backend/src/main/java/com/dtached/media/api/controller/AdminLivestreamController.java`
- Create: `backend/src/main/java/com/dtached/media/api/controller/LivestreamController.java` (public read)
- Create: `backend/src/main/java/com/dtached/media/api/dto/request/UpsertLivestreamRequest.java`
- Create: `backend/src/main/java/com/dtached/media/api/dto/response/LivestreamResponse.java`
- Create: `backend/src/main/java/com/dtached/media/infrastructure/mapper/LivestreamMapper.java`
- Create: `backend/src/test/java/com/dtached/media/infrastructure/repository/LivestreamRepositoryTest.java`
- Create: `backend/src/test/java/com/dtached/media/application/service/LivestreamServiceTest.java`

**Files (frontend):**
- Create: `frontend/src/lib/api/livestreams.ts` — thin wrapper over `api.*`
- Create: `frontend/src/admin/livestreams/LivestreamEditor.tsx` — modal form
- Modify: `frontend/src/lib/translations/admin.ts` — add `livestream.*` keys

**Schema (V92):**
```sql
CREATE TABLE livestreams (
  id          BIGSERIAL PRIMARY KEY,
  game_id     BIGINT REFERENCES games(id) ON DELETE CASCADE,
  event_id    BIGINT REFERENCES tournament_events(id) ON DELETE CASCADE,
  provider    VARCHAR(16) NOT NULL,
  url         TEXT NOT NULL,
  title       VARCHAR(200),
  starts_at   TIMESTAMP,
  is_live     BOOLEAN NOT NULL DEFAULT FALSE,
  created_at  TIMESTAMP NOT NULL DEFAULT NOW(),
  updated_at  TIMESTAMP NOT NULL DEFAULT NOW(),
  CONSTRAINT livestream_provider_chk
    CHECK (provider IN ('YOUTUBE','TWITCH','VIMEO','CUSTOM')),
  CONSTRAINT livestream_target_chk
    CHECK ((game_id IS NOT NULL) OR (event_id IS NOT NULL))
);
CREATE INDEX idx_livestream_game ON livestreams(game_id) WHERE game_id IS NOT NULL;
CREATE INDEX idx_livestream_event ON livestreams(event_id) WHERE event_id IS NOT NULL;
CREATE INDEX idx_livestream_live ON livestreams(is_live) WHERE is_live = TRUE;
```

**Repository queries:**
- `findByGameId(Long)`
- `findByEventId(Long)`
- Custom `@Query`: `findLiveNow()` — `WHERE is_live = TRUE ORDER BY starts_at DESC`

**Endpoints:**
- Admin (`@PreAuthorize("hasRole('ADMIN')")`):
  - `POST /api/admin/livestreams` — upsert by `{gameId|eventId, provider, url, ...}`
  - `PUT /api/admin/livestreams/{id}`
  - `DELETE /api/admin/livestreams/{id}`
- Public (permitted in SecurityConfig):
  - `GET /api/livestreams/live` — list currently live
  - `GET /api/livestreams/game/{gameId}`
  - `GET /api/livestreams/event/{eventId}`

**SecurityConfig:** add `/api/livestreams/**` GET → permitAll.

**Commit:** `feat(#800): livestream entity + admin editor + public endpoints`

---

## Issue #779 — H.1: `player_event_qr` + signed-token generator service

**Rationale:** Players present a QR code at check-in; the ops desk scans it against a signed token to verify registration in one tap.

**Files:**
- Create: `backend/src/main/resources/db/migration/V93__player_event_qr.sql`
- Create: `backend/src/main/java/com/dtached/checkin/domain/entity/PlayerEventQr.java`
- Create: `backend/src/main/java/com/dtached/checkin/infrastructure/repository/PlayerEventQrRepository.java`
- Create: `backend/src/main/java/com/dtached/checkin/application/service/QrTokenService.java` — HMAC-SHA256 signer/verifier, **no IO other than repo access**
- Create: `backend/src/main/java/com/dtached/checkin/application/service/CheckinService.java` — orchestrates issue + verify
- Create: `backend/src/main/java/com/dtached/checkin/api/controller/CheckinController.java`
- Create: `backend/src/main/java/com/dtached/checkin/api/dto/response/QrIssueResponse.java`
- Create: `backend/src/main/java/com/dtached/checkin/api/dto/response/QrVerifyResponse.java`
- Create: `backend/src/test/java/com/dtached/checkin/application/service/QrTokenServiceTest.java`
- Create: `backend/src/test/java/com/dtached/checkin/application/service/CheckinServiceTest.java`
- Create: `backend/src/test/java/com/dtached/checkin/infrastructure/repository/PlayerEventQrRepositoryTest.java`
- Modify: `backend/src/main/java/com/dtached/config/SecurityConfig.java` — permit `GET /api/checkin/verify`

**Schema (V93):**
```sql
CREATE TABLE player_event_qr (
  id                  BIGSERIAL PRIMARY KEY,
  player_id           BIGINT NOT NULL REFERENCES players(id),
  event_id            BIGINT NOT NULL REFERENCES tournament_events(id),
  nonce               VARCHAR(64) NOT NULL UNIQUE,
  expires_at          TIMESTAMP NOT NULL,
  revoked_at          TIMESTAMP,
  last_verified_at    TIMESTAMP,
  created_at          TIMESTAMP NOT NULL DEFAULT NOW(),
  CONSTRAINT qr_player_event_unique UNIQUE (player_id, event_id)
);
CREATE INDEX idx_player_event_qr_lookup ON player_event_qr(player_id, event_id);
```

**Token format (compact, URL-safe):**
`Base64URL(qr_id_u64_be || exp_unix_u64_be) + "." + Base64URL(hmac_sha256(above, APP_QR_SIGNING_SECRET))`

**QrTokenService API:**
```java
String sign(long qrId, Instant expiresAt);
VerifiedToken verify(String token) throws InvalidTokenException; // parses + HMAC-checks only; repo lookup done in CheckinService
record VerifiedToken(long qrId, Instant expiresAt) {}
```

Secret loaded via `@Value("${app.qr-signing-secret}")`, backed by `APP_QR_SIGNING_SECRET` env var (add to `application.properties`).

**Endpoints:**
- `POST /api/checkin/qr/issue` — `authenticated()`, body `{playerId, eventId}`; returns token + expiry. Only player-themselves or ADMIN/COACH/TEAM_MANAGER for their own scope.
- `GET /api/checkin/verify?token=...` — **permitAll** (ops desk uses a kiosk browser without auth); returns `{playerId, playerName, eventId, eventName, status: VALID|EXPIRED|REVOKED|INVALID}`. Updates `last_verified_at`.

**Tests:**
- `QrTokenServiceTest`: round-trip, tampered signature → `InvalidTokenException`, expired → `VerifiedToken` still returned (caller decides), malformed input.
- `CheckinServiceTest`: issue returns token matching DB row; verify with revoked QR → REVOKED status; verify with expired → EXPIRED; verify with unknown id → INVALID.
- `PlayerEventQrRepositoryTest`: unique `(player_id, event_id)` enforced; `findByNonce` works.

**Commit:** `feat(#779): player_event_qr + signed-token check-in service`

---

## Issue #881 — H.10: `EligibilityService` rules engine

**Rationale:** Central place the registration + check-in + admin-review flows call to ask "is this player eligible for this event?" with a structured reason list.

**Files:**
- Create: `backend/src/main/java/com/dtached/registration/application/eligibility/EligibilityService.java`
- Create: `backend/src/main/java/com/dtached/registration/application/eligibility/EligibilityResult.java` (record)
- Create: `backend/src/main/java/com/dtached/registration/application/eligibility/EligibilityReason.java` (enum + message)
- Create: `backend/src/main/java/com/dtached/registration/application/eligibility/rules/*.java` — one class per rule (ApprovalRule, CardTierRule, PaymentRule, AgeRule, DuplicateRegistrationRule) implementing a shared `EligibilityRule` interface
- Create: `backend/src/test/java/com/dtached/registration/application/eligibility/EligibilityServiceTest.java` — one test per rule (mocked repos, pure)
- Create: `backend/src/test/java/com/dtached/registration/application/eligibility/rules/*Test.java` — per-rule unit tests

**API:**
```java
public record EligibilityResult(boolean approved, List<EligibilityReason> reasons) {
  public static EligibilityResult ok() { return new EligibilityResult(true, List.of()); }
  public static EligibilityResult denied(EligibilityReason... r) { return new EligibilityResult(false, List.of(r)); }
}

public enum EligibilityReason {
  PLAYER_NOT_APPROVED,       // player.status != APPROVED
  PLAYER_CARD_TIER_TOO_LOW,  // activeCardTier below event requirement
  PAYMENT_NOT_COMPLETED,     // registration.paymentStatus != PAID
  PLAYER_AGE_BELOW_MIN,
  PLAYER_AGE_ABOVE_MAX,
  DUPLICATE_REGISTRATION,    // existing PlayerEventRegistration for (player,event)
  PLAYER_DOB_MISSING
}

@Service
public class EligibilityService {
  public EligibilityResult check(Long playerId, Long eventId) { ... }
}
```

**Rules (each returns `Optional<EligibilityReason>`):**
1. **ApprovalRule** — `player.status == "APPROVED"` (or whatever the current approval flag is — check `Player.java`; `isVerified == true` is the working proxy).
2. **CardTierRule** — if `event.requiredCardTier` is set (add `required_card_tier INTEGER` to `tournament_events` only if not already present — **check first; don't migrate if unneeded**), player's `activeCardTier >= required`.
3. **PaymentRule** — any `Payment` for `(player, event)` in status `COMPLETED` OR the team's `EventRegistration.paymentStatus == 'PAID'`.
4. **AgeRule** — parse `player.dob` (String → LocalDate); event's `minAge`/`maxAge` if present on `TournamentEvent`. If dob missing → `PLAYER_DOB_MISSING`. If event has no age bounds → pass.
5. **DuplicateRegistrationRule** — `playerEventRegistrationRepository.existsByPlayerIdAndEventId(...)`.

**Purity:** service + rules only depend on repositories (no Spring web, no clock — inject `Clock` for testability). No DB writes.

**Tests:** scenario-based — happy path, each reason in isolation, multiple reasons combined.

**Commit:** `feat(#881): EligibilityService rules engine for registration/check-in`

---

## Ordering

1. Branch: `feat/wave2-gh-group` off `main`.
2. Issue #793 → commit → push (new branch).
3. Issue #800 → commit → push.
4. Issue #779 → commit → push.
5. Issue #881 → commit → push.
6. After each push: `cd backend && ./mvnw -q test` must pass before `git push`. Frontend gate `npx tsc --noEmit && npm test -- --run` runs after #800 (the only frontend-touching issue).
7. No PR opened from this branch (staging PR #888 is upstream).
