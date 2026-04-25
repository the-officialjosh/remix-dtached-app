# E-group audit — feat/wave-e-group-closeout

Branch base: `d9621fdf` (origin/feat/tournament-v2 head after PR #905).
Free Flyway version: V116+ (V114, V115 already used).

| # | Title | Status | Evidence |
|---|---|---|---|
| 741 | E.1 stat_definition seeds | SHIPPED | `V88__stat_definition.sql` 9 7v7 + 9 5v5 rows; `StatDefinition.java` entity exists. |
| 746 | E.2 PlayerStatController | SHIPPED | Controller + Service + `V91__player_game_stat.sql`. (No PUT update endpoint, but issue body lists POST/DELETE; the PUT mentioned in 770 will be added in 770 implementation.) |
| 752 | E.3 team_game_stat rollup | MISSING | No `TeamGameStat*` files. PlayerStatService doesn't trigger any aggregation. |
| 758 | E.4 public leaders endpoint | PARTIAL | `StatLeaderController` exposes `/stat-leaders` returning all stats. Spec wants `/leaders?stat=&type=TEAM\|PLAYER&limit=`. Add additive endpoint. |
| 763 | E.5 staff stat-entry UI | MISSING | No frontend stat-entry component. C.1 scoring portal doesn't exist either; ship a standalone scorer page wired to existing endpoints. |
| 770 | E.6 stat correction audit | MISSING | PlayerStatService has no AuditService calls; no PUT endpoint exists yet. Add update endpoint + audit. |
| 776 | E.7 stats on public player profile | SHIPPED | `PublicPlayerService.buildCareerStats()` queries `PlayerGameStatRepository.sumByPlayer()`. PublicPlayerPage renders `careerStats`. |
| 781 | E.8 stat-leaders module on event pages | SHIPPED | `events/StatLeaders.tsx` rendered in `EventsPage.tsx` line 601. |
| 835 | E.10 Award entity + admin selector | MISSING | No Award* files in backend. |
| 851 | E.11 Award type seeds | MISSING | Depends on 835. Will add seeds via DB lookup table OR enum metadata. |
| 862 | E.12 Top-performers union | MISSING | Depends on 835. Need /top-performers endpoint. |
| 869 | E.13 auto per-stat leaderboards on event pages | SHIPPED | StatLeaders component renders all per-stat leaders from /stat-leaders endpoint on event detail. |

## Implementation order
1. 752 — TeamGameStat entity + repo + V116 migration + TeamStatAggregationService + wire from PlayerStatService.
2. 770 — Add PUT endpoint + audit on update/delete.
3. 758 — Additive `/leaders?stat=&type=&limit=` endpoint reusing existing repos.
4. 835 — Award entity + V117 migration + AwardService + admin endpoints.
5. 851 — Seed via Java metadata + frontend translations + (optionally) award_type_metadata table; keep simple: enum metadata in code, translation labels for display.
6. 862 — Top-performers union endpoint + minimal frontend module on event page.
7. 763 — Standalone scorer stat-entry page + route.
8. SHIPPED claim commit: 741, 746, 776, 781, 869.
