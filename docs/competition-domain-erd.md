# Competition Domain ERD and Decision Log

- Wave: 1 (deferred deliverable for issue #723 — A.1 audit and normalise competition domain model)
- Date: 2026-04-24
- Branch: `feat/tournament-v2`
- Migrations covered: V82 through V113 inclusive (the Tournament v2 wave)

## Purpose

Capture the post-W2/W3 competition entity graph as it ships on `feat/tournament-v2`,
plus the modelling decisions that future contributors need to know but cannot infer
from the code alone. This document is a contract: any further mutation of these
entities should land alongside an update to the ERD and the decision log.

## Scope

In scope: every JPA entity that participates in event scheduling, scoring,
standings, brackets, rankings, media, sponsorship, livestream, on-site check-in,
and player privacy. Anything in `domain/entity/` (or `application/...` for
loose-FK entities such as `EventEligibilityConfig`) under the following packages:

- `com.dtached.event.*` (events, divisions, games, packages, brackets, scoring)
- `com.dtached.team.*` (teams, staff)
- `com.dtached.player.*` (players, privacy, cards, division assignments, interests)
- `com.dtached.registration.*` (event-registration aggregate, eligibility config)
- `com.dtached.checkin.*` (on-site QR check-in)
- `com.dtached.media.*` (media, tags, highlights, livestream)
- `com.dtached.sponsor.*` (sponsors, placements)
- `com.dtached.ranking.*` (snapshots, entries, overrides)

Out of scope unless they FK into the competition graph: `auth.User`,
`payment.Payment`, `notification.*`, `audit.*`. These appear as lightly-modelled
boundary nodes only when a competition entity points at them.

References: V82 through V113 SQL migrations under
`backend/src/main/resources/db/migration/`. Each decision in the log below cites
the entity Java file and line range it concerns.

## Entity inventory

Total entities documented: 35 (across nine logical sections below).

Grouped by section:

- Core scheduling (8): `TournamentEvent`, `EventDivision`, `Field`,
  `EventPackage`, `EventRegistration`, `EventRegistrationPlayer`,
  `PlayerEventRegistration`, `EventEligibilityConfig`.
- Roster (4): `Team`, `TeamStaff`, `Player`, `PlayerCard`.
- Scoring (5): `Game`, `GameStatusHistory`, `GamePlay`, `GameScoreCorrection`,
  `StaffScoreIdempotency`.
- Stats (2): `StatDefinition`, `PlayerGameStat`.
- Standings and brackets (5): `StandingsEntry`, `EventForfeitDefaults`,
  `EventTiebreakerConfig`, `Bracket`, `BracketNode`, `BracketCorrection`.
- Rankings (3): `RankingSnapshot`, `RankingEntry`, `RankingOverride`.
- Media and livestream (5): `Media`, `MediaTag`, `PlayerHighlight`,
  `Livestream`, `EventRecap`.
- Sponsorship (2): `Sponsor`, `SponsorPlacement`.
- Privacy and check-in (4): `PlayerPrivacy`, `PlayerDivisionAssignment`,
  `PlayerInterest`, `EventCheckIn`, `PlayerEventQr`, `QrSigningSecret`.

(Counts overlap because a few entities — `BracketCorrection`, `EventRecap` —
straddle two functional groups; the ERD below uses one logical home each.)

## Mermaid ERD

The diagram below uses one row per load-bearing column (5 to 10 per entity) plus
relationship cardinality. Lazy `@ManyToOne` references are drawn `}o--||`;
`@OneToMany` aggregates are `||--o{`; `@OneToOne` is `||--||`. Loose FKs (plain
`Long` columns with no JPA association — see Decisions 3 and 6) are drawn as
dashed relationships `}o..||`.

```mermaid
erDiagram
    TournamentEvent {
        Long id PK
        String name
        String slug UK
        String status
        LocalDate startDate
        LocalDate endDate
        Integer requiredCardTier
        String eventType
        LocalDateTime deletedAt
    }

    EventDivision {
        Long id PK
        Long event_id FK
        String name
        String slug
        PeriodFormat periodFormat
        Integer periodDurationSeconds
        Integer maxTeams
    }

    Field {
        Long id PK
        Long event_id FK
        String name
        String surfaceType
        String status
        BigDecimal gpsLat
        BigDecimal gpsLng
    }

    EventPackage {
        Long id PK
        Long event_id FK
        String name
        BigDecimal price
        String scope
        Boolean isDefault
        Integer sortOrder
    }

    EventRegistration {
        Long id PK
        Long version
        Long event_id FK
        Long division_id FK
        Long team_id FK
        Long payment_id FK
        Long package_id FK
        String status
        String paymentStatus
        Integer purchasedSlots
        Integer paidSlots
        Boolean rosterLocked
        LocalDateTime registeredAt
    }

    EventRegistrationPlayer {
        Long id PK
        Long event_registration_id FK
        Long player_id FK
        Boolean cardCoveragePurchased
    }

    PlayerEventRegistration {
        Long id PK
        Long event_id FK
        Long player_id FK
        Long user_id FK
        Long division_id FK
        Long package_id FK
        String status
        String paymentStatus
        Boolean hasTeam
    }

    EventEligibilityConfig {
        Long id PK
        Long event_id "loose FK"
        EligibilityRuleType ruleType
        Boolean enabled
        String value
        Long createdByUserId "loose FK"
        LocalDateTime deletedAt
    }

    Team {
        Long id PK
        String name
        String slug UK
        String teamTag UK
        String status
        Boolean rosterLocked
        Integer pts
        Integer pf
        Integer pa
        LocalDateTime deletedAt
    }

    TeamStaff {
        Long id PK
        Long user_id FK
        Long team_id FK
        TeamStaffRole role
        String status
        Long approvedByUserId
    }

    Player {
        Long id PK
        Long user_id FK
        Long team_id FK
        String firstName
        String lastName
        String status
        String playerTag UK
        String scoutingSlug UK
        Integer activeCardTier
        Integer maxUnlockedCardTier
        String waiverStatus
        LocalDateTime deletedAt
    }

    PlayerCard {
        Long id PK
        Long player_id FK
        String cardNumber
        String status
        String paymentStatus
    }

    PlayerPrivacy {
        Long id PK
        Long player_id FK
        Boolean isMinor
        Boolean hideDob
        Boolean hideCity
        Boolean hideHeightWeight
        Boolean hideParentContact
        LocalDateTime parentConsentAt
    }

    PlayerDivisionAssignment {
        Long id PK
        Long player_id FK
        Long division_id FK
        DivisionAssignmentStatus status
        Long approved_by_user_id FK
    }

    PlayerInterest {
        Long id PK
        Long team_id FK
        Long player_id FK
        String direction
        String status
    }

    Game {
        Long id PK
        Long event_id FK
        Long division_id FK
        Long field_id FK
        Long home_team_id FK
        Long away_team_id FK
        String status
        Integer homeScore
        Integer awayScore
        Integer period
        Integer clockSeconds
        Boolean isClockRunning
        Boolean isForfeit
        Long forfeitTeamId
        LocalDateTime deletedAt
    }

    GameStatusHistory {
        Long id PK
        Long game_id FK
        String fromStatus
        String toStatus
        Long changedByUserId
        String reason
    }

    GamePlay {
        Long id PK
        Long game_id FK
        Long team_id FK
        Long created_by_user_id FK
        Integer period
        Integer clockSeconds
        PlayType playType
        Integer homeScoreAfter
        Integer awayScoreAfter
    }

    GameScoreCorrection {
        Long id PK
        Long game_id FK
        Long play_id FK
        Long corrected_by_user_id FK
        Integer previousHomeScore
        Integer previousAwayScore
        Integer newHomeScore
        Integer newAwayScore
        String reason
        String idempotencyKey
    }

    StaffScoreIdempotency {
        Long user_id PK
        String key PK
        Long gameId
        String requestHash
        LocalDateTime expiresAt
    }

    StatDefinition {
        Long id PK
        String code UK
        String label
        StatSportFormat sportFormat
        StatSide side
        StatAggregateType aggregateType
    }

    PlayerGameStat {
        Long id PK
        Long game_id FK
        Long player_id FK
        Long stat_definition_id FK
        Long recorded_by_user_id FK
        Integer value
        LocalDateTime occurredAt
    }

    StandingsEntry {
        Long id PK
        Long event_id FK
        Long team_id FK
        Long division_id FK
        Integer gp
        Integer w
        Integer l
        Integer t
        Integer pf
        Integer pa
        Integer pts
        BigDecimal winPct
        Integer seed
        Boolean manualSeedOverride
    }

    EventForfeitDefaults {
        Long id PK
        Long event_id FK
        Integer forfeitWinnerScore
        Integer forfeitLoserScore
    }

    EventTiebreakerConfig {
        Long id PK
        Long event_id FK
        String tiebreakerOrder
    }

    Bracket {
        Long id PK
        Long event_id FK
        BracketType bracketType
        LocalDateTime deletedAt
    }

    BracketNode {
        Long id PK
        Long bracket_id FK
        Long home_team_id FK
        Long away_team_id FK
        Long winner_team_id FK
        Long game_id FK
        Long winner_advances_to_node_id FK
        Long loser_advances_to_node_id FK
        Integer nodeNumber
        Integer round
    }

    BracketCorrection {
        Long id PK
        Long bracket_node_id FK
        Long old_winner_team_id FK
        Long new_winner_team_id FK
        Long adminUserId
        String reason
    }

    RankingSnapshot {
        Long id PK
        RankingScopeType scopeType
        String scopeRef
        Integer season
        StatSportFormat sportFormat
        LocalDateTime computedAt
    }

    RankingEntry {
        Long id PK
        Long snapshot_id FK
        RankingSubjectType subjectType
        Long subjectId "loose FK"
        Integer rank
        BigDecimal score
        String explanationJson
    }

    RankingOverride {
        Long id PK
        RankingScopeType scopeType
        String scopeRef
        RankingSubjectType subjectType
        Long subjectId "loose FK"
        Integer overrideRank
        String reason
        Long createdBy
        LocalDateTime deletedAt
    }

    Media {
        Long id PK
        Long player_id FK
        Long team_id FK
        Long event_id FK
        Long uploaded_by_user_id FK
        String url
        String type
        Boolean isPremium
        MediaVisibility visibility
        LocalDateTime publishedAt
    }

    MediaTag {
        Long id PK
        Long media_id FK
        MediaTagEntityType entityType
        Long entityId "loose FK"
    }

    PlayerHighlight {
        Long id PK
        Long player_id FK
        Long media_id FK
        HighlightLabel label
        Boolean isFeatured
        Integer orderIndex
        LocalDateTime deletedAt
    }

    Livestream {
        Long id PK
        Long game_id FK
        Long event_id FK
        LivestreamProvider provider
        String url
        Boolean isLive
        LivestreamStatus status
        LocalDateTime startsAt
    }

    EventRecap {
        Long id PK
        Long event_id FK
        String title
        String bodyMarkdown
        RecapStatus status
        LocalDateTime publishedAt
        LocalDateTime deletedAt
    }

    Sponsor {
        Long id PK
        String name
        String logoUrl
        String websiteUrl
        Boolean isActive
        LocalDateTime deletedAt
    }

    SponsorPlacement {
        Long id PK
        Long sponsor_id FK
        Long event_id FK
        SponsorSlot slot
        LocalDateTime activeFrom
        LocalDateTime activeTo
        long clickCount
    }

    EventCheckIn {
        Long id PK
        Long eventId "loose FK"
        Long playerId "loose FK"
        Long teamId "loose FK"
        Long divisionId "loose FK"
        CheckInStatus status
        Long checkedInByUserId
        CheckInResolveReason resolvedReason
        LocalDateTime resolvedAt
        LocalDateTime deletedAt
    }

    PlayerEventQr {
        Long id PK
        Long playerEventRegistrationId "loose FK"
        LocalDateTime issuedAt
        LocalDateTime expiresAt
        LocalDateTime redeemedAt
        LocalDateTime revokedAt
    }

    QrSigningSecret {
        Long id PK
        String label UK
        String secretValue
        QrSigningSecretStatus status
        LocalDateTime activatedAt
        LocalDateTime deprecatedAt
    }

    User {
        Long id PK
        String email
    }

    Payment {
        Long id PK
        Long event_registration_id "loose FK"
        BigDecimal amount
        String status
    }

    %% --- Core scheduling ---
    TournamentEvent ||--o{ EventDivision : has
    TournamentEvent ||--o{ Field : has
    TournamentEvent ||--o{ EventPackage : offers
    TournamentEvent ||--o{ EventRegistration : receives
    TournamentEvent ||--o{ PlayerEventRegistration : receives
    TournamentEvent ||--o{ EventRecap : has
    TournamentEvent ||--o{ EventForfeitDefaults : configures
    TournamentEvent ||--o{ EventTiebreakerConfig : configures
    TournamentEvent }o..|| EventEligibilityConfig : "configures (loose)"
    EventDivision ||--o{ EventRegistration : groups
    EventDivision ||--o{ PlayerEventRegistration : groups
    EventDivision ||--o{ Game : groups
    EventPackage ||--o{ EventRegistration : "selected by"
    EventPackage ||--o{ PlayerEventRegistration : "selected by"

    %% --- Registration / roster ---
    EventRegistration ||--o{ EventRegistrationPlayer : roster
    Team ||--o{ EventRegistration : registers
    Team ||--o{ Player : roster
    Team ||--o{ TeamStaff : staffed_by
    User ||--o{ TeamStaff : holds_role
    User ||--o{ Player : "owns profile"
    Player ||--o{ EventRegistrationPlayer : registered_via
    Player ||--o{ PlayerEventRegistration : registered_via
    Player ||--|| PlayerPrivacy : has
    Player ||--|| PlayerCard : has
    Player ||--o{ PlayerDivisionAssignment : assigned_to
    Player ||--o{ PlayerInterest : "expresses / receives"
    Team ||--o{ PlayerInterest : "expresses / receives"
    EventRegistration }o--|| Payment : "payment_id (loose)"
    Payment }o..|| EventRegistration : "event_registration_id (loose)"

    %% --- Scoring ---
    TournamentEvent ||--o{ Game : schedules
    Field ||--o{ Game : hosts
    Team ||--o{ Game : home
    Team ||--o{ Game : away
    Game ||--o{ GameStatusHistory : transitions
    Game ||--o{ GamePlay : "play-by-play"
    Game ||--o{ GameScoreCorrection : corrections
    GamePlay ||--o{ GameScoreCorrection : "optional ref"
    User ||--o{ GamePlay : recorded_by
    User ||--o{ GameScoreCorrection : corrected_by
    User ||--o{ StaffScoreIdempotency : owns_key
    Game ||--o{ PlayerGameStat : produces
    Player ||--o{ PlayerGameStat : earns
    StatDefinition ||--o{ PlayerGameStat : typed_by

    %% --- Standings / brackets ---
    TournamentEvent ||--o{ StandingsEntry : standings
    Team ||--o{ StandingsEntry : ranked_in
    EventDivision ||--o{ StandingsEntry : "scoped by (optional)"
    TournamentEvent ||--o{ Bracket : has
    Bracket ||--o{ BracketNode : nodes
    BracketNode ||--o{ BracketNode : "winner_advances_to"
    BracketNode ||--o{ BracketNode : "loser_advances_to"
    Game ||--o{ BracketNode : realises
    Team ||--o{ BracketNode : "home / away / winner"
    BracketNode ||--o{ BracketCorrection : corrected_by
    Team ||--o{ BracketCorrection : "old / new winner"

    %% --- Rankings ---
    RankingSnapshot ||--o{ RankingEntry : contains
    RankingSnapshot }o..|| Player : "subjectId (loose)"
    RankingSnapshot }o..|| Team : "subjectId (loose)"
    RankingOverride }o..|| Player : "subjectId (loose)"
    RankingOverride }o..|| Team : "subjectId (loose)"

    %% --- Media / livestream ---
    Player ||--o{ Media : appears_in
    Team ||--o{ Media : owns
    TournamentEvent ||--o{ Media : tagged_with
    User ||--o{ Media : uploaded_by
    Media ||--o{ MediaTag : tagged
    MediaTag }o..|| Player : "entityId (loose)"
    MediaTag }o..|| Team : "entityId (loose)"
    MediaTag }o..|| TournamentEvent : "entityId (loose)"
    Player ||--o{ PlayerHighlight : highlighted_by
    Media ||--o{ PlayerHighlight : surfaces
    Game ||--o{ Livestream : streams
    TournamentEvent ||--o{ Livestream : "event-level stream"

    %% --- Sponsorship ---
    Sponsor ||--o{ SponsorPlacement : placed_via
    TournamentEvent ||--o{ SponsorPlacement : "shows sponsor in slot"

    %% --- Check-in ---
    EventCheckIn }o..|| TournamentEvent : "event (loose)"
    EventCheckIn }o..|| Player : "player (loose)"
    EventCheckIn }o..|| Team : "team (loose)"
    EventCheckIn }o..|| EventDivision : "division (loose)"
    PlayerEventQr }o..|| PlayerEventRegistration : "registration (loose)"
```

## Decision log

The decisions below are listed in rough order of "what surprises a new
contributor first". Each one cites the canonical entity file and the line(s)
that prove the decision is in force on `feat/tournament-v2`.

1. **`Game.status` stays a free-form `VARCHAR` until the A.6 enum normalisation pass.**
   `Game.java:36-38` declares `private String status = "scheduled"`; the
   header comment in `V82__game_status_columns.sql` (lines 7-11) is explicit:
   "This migration does NOT convert it to an enum to avoid breaking writes that
   still use the lowercase value; the lifecycle state machine (A.6) will normalize
   values in a follow-up migration before adding a CHECK constraint."
   The append-only `GameStatusHistory` table (`GameStatusHistory.java:25-29`)
   was added in V82 to capture every transition so we have an audit trail to
   replay during the future normalisation. Keeping `status` as text right now
   is therefore a deliberate cost-avoidance decision — converting in-place
   without first reconciling lowercase legacy values (`scheduled`, `live`)
   with the new uppercase machine (`SCHEDULED`, `LIVE`, `HALFTIME`, `FINAL`,
   `FORFEIT`, `NO_CONTEST`) would have rolled live games during W2.

2. **`Player`-to-`Team` membership is a single FK; per-event participation goes through `EventRegistration`.**
   `Player.team` is a direct `@ManyToOne` (`Player.java:30-33`) so a player
   only ever belongs to one club at a time. Per-event roster is mediated by
   `EventRegistration` (`EventRegistration.java:42-44`, `team_id`) plus its
   child collection `EventRegistrationPlayer` (`EventRegistration.java:89-91`,
   unique on `(event_registration_id, player_id)` per
   `EventRegistrationPlayer.java:11-13`). This shape lets the same `Player`
   appear on different teams across different events without cloning the
   profile, while the bidirectional helpers on `Player.assignToTeam` /
   `Team.addPlayer` (`Player.java:194-210`, `Team.java:100-117`) keep the
   single-team invariant in-memory. The `PlayerEventRegistration` table
   (`PlayerEventRegistration.java:21-74`) is a parallel "individual signup"
   path used when a player registers without a team — it deliberately does
   not link through `EventRegistration` because there is no team aggregate
   to attach to.

3. **`Payment.eventRegistrationId` is an unmanaged FK `Long`, not a JPA association.**
   `Payment.java:62-63` declares `@Column(name = "event_registration_id")
   private Long eventRegistrationId;` with no `@ManyToOne` and no DB-level
   `REFERENCES`. The reverse side, `EventRegistration.payment`
   (`EventRegistration.java:46-48`), is a real `@ManyToOne`. This asymmetry is
   intentional: `payment` is a sibling bounded context that participates in
   the registration aggregate by being pointed at, but it must remain
   importable into the registration package without causing a dependency
   cycle. The same rule is mirrored across `PlayerEventQr.playerEventRegistrationId`
   (`PlayerEventQr.java:32-33`), `EventCheckIn` (`EventCheckIn.java:55-66`),
   and `EventEligibilityConfig.eventId` (`EventEligibilityConfig.java:46-47`)
   — every "downstream-of-registration" module keeps its FKs loose so the
   compile graph stays acyclic. The cost is that orphan rows can theoretically
   linger if a registration is hard-deleted; in practice we only soft-delete,
   so the loose FK never resolves to a missing row.

4. **Slugs were added in V83 as nullable + UNIQUE-when-present, not as `NOT NULL UNIQUE` upfront.**
   `TournamentEvent.slug` (`TournamentEvent.java:65-66`) is `@Column(unique =
   true, length = 120)` with no `nullable = false`; `Team.slug`
   (`Team.java:68-69`) and `EventDivision.slug` (`EventDivision.java:35-36`)
   follow the same pattern. The V83 migration header explains why: slugs are
   generated from the entity name via a PL/pgSQL `dtached_slugify()` function
   and then disambiguated by appending the numeric id during backfill, so an
   "all-historical-rows-must-have-a-unique-slug" precondition could not be
   asserted in a single transaction — instead the constraint is `UNIQUE` on
   non-null values, the backfill populates rows, and a follow-up migration
   (post-Wave-1) is what would tighten it to `NOT NULL`. Generating slugs
   eagerly during entity creation is owned by the application (see service
   layer); the column itself is permissive so an old test fixture that
   forgets to set it does not crash on insert.

5. **`PlayerPrivacy` defaults every `hide_*` flag to `TRUE` for minor-safety.**
   `PlayerPrivacy.java:36-50` sets `hideDob`, `hideCity`, `hideHeightWeight`,
   and `hideParentContact` to `Builder.Default = true`. The class Javadoc
   (`PlayerPrivacy.java:11-20`) calls out that this implements master plan
   §13 decision 5: when the service layer determines the player is under 18
   it sets `isMinor = true` and leaves the hide flags at their TRUE defaults;
   admins can only flip them to FALSE after `parentConsentAt` is recorded via
   the (future) parent-confirmation workflow. Defaulting to "hidden" rather
   than "visible" means a freshly-created `PlayerPrivacy` row is safe to read
   from any public DTO before the consent state is even known — the
   strictness is the default, and consent unlocks visibility, not the other
   way around.

6. **Loose FKs (`Long` columns with no `@ManyToOne`) are the standard pattern for cross-package references.**
   Beyond `Payment.eventRegistrationId` (Decision 3), the same shape recurs
   in `EventCheckIn` (`EventCheckIn.java:55-66`, FKs to event/player/team/
   division all `Long`), `PlayerEventQr` (`PlayerEventQr.java:32-33`),
   `EventEligibilityConfig` (`EventEligibilityConfig.java:46-47`), and the
   ranking subject pointer (`RankingEntry.java:44-45` and
   `RankingOverride.java:50-53`, both with `subject_id BIGINT` and a discriminator
   enum). The class Javadocs are explicit that this is a deliberate
   acyclic-import discipline; for `RankingEntry` it also reflects that the
   subject can be either a `Player` or a `Team` and no single FK target
   would type-check. DB-level integrity is still enforced by `REFERENCES`
   in the corresponding migration where one target table exists; the JPA
   side just stays loose.

7. **`Team` carries denormalised cumulative standings columns (`gp`, `wins`, `losses`, `pts`, `pf`, `pa`, `pd`) in addition to `StandingsEntry`.**
   `Team.java:50-57` declares eight integer counters with `@Builder.Default
   = 0`; `StandingsEntry` (`StandingsEntry.java:46-86`) carries the same
   numbers per (event, team, division). The legacy fields on `Team` predate
   the per-event standings table and feed the old "team profile" cards;
   `StandingsEntry` is the per-event source of truth recomputed by
   `StandingsService.recomputeForEvent()` on every FINAL or FORFEIT
   transition (per the class Javadoc, `StandingsEntry.java:13-23`). Both
   live for now because removing the `Team` columns is a frontend-coupled
   migration that is not on the Tournament v2 critical path; this is
   tracked in the open-questions section below.

8. **Brackets use a self-referential graph (`winner_advances_to`, `loser_advances_to`) rather than a separate edge table.**
   `BracketNode.java:61-67` carries two self-FKs for routing winners and
   losers to subsequent nodes. The class Javadoc (`BracketNode.java:11-22`)
   explicitly justifies this for `DOUBLE_ELIM` support without an extra
   join table, and notes that the partial unique index
   `idx_bracket_node_uniq(bracket_id, node_number) WHERE deleted_at IS NULL`
   (in V90) keeps node numbers unique per active bracket while preserving
   soft-deleted history. The trade-off is that "list every node downstream
   of this one" is a recursive query, which we accept because brackets cap
   at ~32 nodes per round in practice.

9. **`EventTiebreakerConfig` stores the tiebreaker ladder as CSV, not JSON.**
   `EventTiebreakerConfig.java:43-45` keeps `tiebreaker_order VARCHAR(255)`
   with a comma-separated list of enum names; the class Javadoc
   (lines 17-25) calls out that this is "stored as CSV rather than JSON so
   H2-backed slice tests don't require the Hibernate JSON type to be
   registered." A defensive parser at `EventTiebreakerConfig.java:56-71`
   silently drops unknown or blank tokens so a bad write can never poison
   the recompute. The decision trades a small amount of representation
   purity for a much simpler test stack — `@DataJpaTest` slices stay
   PostgreSQL-extension-free.

10. **`StatDefinition` rows are immutable seed data and never soft-deleted.**
    `StatDefinition.java:33-34` extends plain `BaseEntity`, not
    `SoftDeletableEntity`; the class Javadoc (lines 14-24) is explicit:
    "StatDefinition rows are never soft-deleted; they are immutable seed
    data." Any legitimate "remove a stat" operation is supposed to deprecate
    the code rather than delete the row, because every historical
    `PlayerGameStat` keeps a hard FK to its `StatDefinition`
    (`PlayerGameStat.java:40-42`, `optional = false`). This is what lets
    standings recompute correctly months later — the aggregate strategy
    (`SUM`, `MAX`, `COUNT`) is read live from the definition row, not
    snapshotted on the stat.

11. **Score corrections are append-only; no row in `game_play` is ever mutated.**
    `GameScoreCorrection.java:11-22` records the before/after snapshot and
    the optional reference to a prior `GamePlay` row; the class Javadoc
    states "Corrections never mutate prior `GamePlay` rows — they append a
    reversal row instead — so this table + game_play together form the full
    audit trail." The companion idempotency table (`StaffScoreIdempotency`,
    keyed on `(user_id, idempotency_key)` per `StaffScoreIdempotency.java:32-38`)
    deduplicates POSTs scoped to a user, so two referees scoring the same
    game with overlapping client-generated keys do not collide. Together
    these three tables (`game_play`, `game_score_correction`,
    `staff_score_idempotency`) implement plan C.9/C.11 without ever
    overwriting recorded state.

12. **Audit-log inserts are best-effort: failures must never roll back the caller's transaction.**
    Per the project CLAUDE.md and the recurring pattern in service code,
    rows in `GameStatusHistory`, `BracketCorrection`, `GameScoreCorrection`,
    and the eligibility audit log are intended to be written from a
    `try/catch` inside the calling service so that audit infrastructure
    failures do not poison the business-critical write. The entity classes
    therefore intentionally carry no `@Version` and no required FKs that
    would force the parent transaction to roll back — see
    `GameStatusHistory.java:21-35`, `BracketCorrection.java:27-46`. New
    audit-style tables added downstream of Wave 1 should follow the same
    pattern.

## Open questions and follow-ups

- `Payment.eventRegistrationId` has no DB-level `REFERENCES` clause. The
  current loose-FK pattern (Decision 3) covers the JPA side, but a strict
  `REFERENCES event_registrations(id)` constraint on the `payments` table
  would prevent silent orphan rows from a botched soft-delete cascade.
  Worth re-evaluating once payment-flow tests cover the rollback path.
- `Team` carries denormalised standings counters (`gp`, `wins`, ..., `pd`)
  that duplicate `StandingsEntry`. Once the frontend migrates fully to the
  per-event `StandingsEntry` API, those columns should be dropped from
  `Team` to avoid two divergent sources of truth (Decision 7).
- `EventCheckIn` is soft-deletable (`deleted_at IS NULL` SQL restriction)
  but `PlayerEventQr` is not. A revoked QR is currently signalled by
  `revokedAt` on the same row; consider whether a soft-delete column would
  align it with the rest of the check-in subgraph.
- `RankingEntry.subjectId` and `RankingOverride.subjectId` are both loose
  pointers discriminated by `subjectType`. We have no DB-level guarantee
  that a `subjectId` actually refers to a live `Player` or `Team`. A
  periodic integrity job would close the gap.
- `PlayerInterest` has no soft-delete and no created/updated timestamps
  beyond the `BaseEntity` defaults. If we later need to audit "who declined
  whom and when", the schema will need extending.
- `Player.team` is a single FK, but the codebase models per-event team
  through `EventRegistration` (Decision 2). The denormalised `Player.team`
  is therefore best thought of as "current club", not "team for any given
  event"; some service callers still treat it as the latter and should be
  audited as part of the A.6 wave.
- `EventDivision.slug` is unique only via the V83 backfill convention; the
  column has no `unique = true` (compare `TournamentEvent.slug` /
  `Team.slug`). If/when a future migration hardens slugs to `NOT NULL
  UNIQUE` (Decision 4), the per-event scoping for division slugs needs an
  explicit composite unique index.
- The `games.field` free-text column (`Game.java:27`) coexists with
  `Game.fieldEntity` (`Game.java:65-67`); the legacy text column should be
  dropped once all callers go through the FK.
