# Wave 2-F Group Audit (rankings + scouting)

Per-issue audit decisions for the F-group fan-out on `feat/tournament-v2`.

## #743 — F.1 Database schema: ranking_snapshot + ranking_entry

**Status:** SHIPPED (claim only).

Verified evidence on `feat/tournament-v2` before this branch opened:

- Migration `backend/src/main/resources/db/migration/V89__ranking_snapshot_and_entry.sql`
  creates both `ranking_snapshot` and `ranking_entry` with the
  scope/subject CHECK constraints, JSONB explanation column, and the
  uniqueness + lookup indexes called for in the spec.
- JPA entities `RankingSnapshot` and `RankingEntry` plus enums
  `RankingScopeType` / `RankingSubjectType` exist under
  `backend/src/main/java/com/dtached/ranking/domain/`.
- Repositories `RankingSnapshotRepository` and `RankingEntryRepository`
  back the upcoming F.2/F.3 services and the already-wired
  `AdminRankingController` / `PublicRankingController`.

No further schema or code change is required for F.1. Closing alongside
the F.7 work in this PR.

## #773 — F.7 Enhanced scouting profile fields

**Status:** Schema + entity SHIPPED in V115 / Player.java; this PR adds
the missing admin write surface.

Already-shipped pieces on `feat/tournament-v2`:

- `V115__player_scouting_profile.sql` adds `graduation_year`,
  `team_history JSONB`, `awards JSONB`, with a graduation-year range
  check and a partial index. `scouting_slug` itself was added in V83.
- `Player` entity exposes `scoutingSlug`, `graduationYear`,
  `teamHistory`, `awards` (with `@JdbcTypeCode(SqlTypes.JSON)` on the
  JSONB columns), plus the existing `bio` / `position` / `height` /
  `weight` fields the spec calls for.
- `ScoutingProfileDTO` + `PublicScoutingController` already serve the
  public-facing read side.

Gap closed in this PR: `PUT /api/admin/players/{id}/scouting-profile`
admin write endpoint with a validated DTO, `@PreAuthorize('ADMIN')`, and
audit logging. No new migration needed — every column already exists.
