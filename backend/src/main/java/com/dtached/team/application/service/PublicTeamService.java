package com.dtached.team.application.service;

import com.dtached.event.domain.entity.Game;
import com.dtached.event.infrastructure.repository.GameRepository;
import com.dtached.player.domain.entity.Player;
import com.dtached.team.api.response.PublicTeamResponse;
import com.dtached.team.api.response.PublicTeamResponse.PublicRosterEntry;
import com.dtached.team.api.response.PublicTeamResponse.PublicTeamGame;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.infrastructure.repository.TeamRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * Read-only aggregate loader for {@code GET /api/public/teams/{slug}}.
 * Composes roster / season-record / upcoming / past payloads for the
 * public team page. Roster entries are narrowed to name/pos/#/photo/
 * scoutingSlug — all PII-adjacent fields stay inside the player module.
 *
 * <p>Note: {@link Game#getStatus()} is persisted as a {@link String}, not
 * the {@code GameStatus} enum, so status filtering uses case-insensitive
 * string compares. {@code upcoming} = SCHEDULED/LIVE/HALFTIME (in-progress),
 * {@code past} = FINAL/FORFEIT (terminal with outcome, matching
 * {@code StandingsService}). POSTPONED/CANCELLED/NO_CONTEST are intentionally
 * dropped from this MVP view.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PublicTeamService {

    private static final Set<String> UPCOMING_STATUSES = Set.of("SCHEDULED", "LIVE", "HALFTIME");
    private static final Set<String> PAST_STATUSES = Set.of("FINAL", "FORFEIT");

    /** Maximum number of upcoming fixtures surfaced on the public team page. */
    private static final int UPCOMING_LIMIT = 5;
    /** Maximum number of past results surfaced on the public team page. */
    private static final int PAST_LIMIT = 10;

    private final TeamRepository teamRepository;
    private final GameRepository gameRepository;

    public PublicTeamResponse getBySlug(String slug) {
        Team team = teamRepository.findBySlug(slug)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "team not found"));

        // D.14 (#850): only APPROVED teams are visible on the public page.
        // Pending / other pre-approval states surface as "not_published" so the
        // frontend can render UnpublishedState instead of a generic error.
        if (!"APPROVED".equals(team.getStatus())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "not_published");
        }

        List<PublicRosterEntry> roster = team.getPlayers().stream()
                .sorted(Comparator.comparing(Player::getLastName, Comparator.nullsLast(Comparator.naturalOrder())))
                .map(p -> PublicRosterEntry.builder()
                        .scoutingSlug(p.getScoutingSlug())
                        .firstName(p.getFirstName())
                        .lastName(p.getLastName())
                        .position(p.getPosition())
                        .number(p.getNumber())
                        .photoUrl(p.getPhotoUrl())
                        .verified(Boolean.TRUE.equals(p.getIsVerified()))
                        .build())
                .toList();

        List<Game> allGames = gameRepository.findByHomeTeamIdOrAwayTeamId(team.getId(), team.getId());

        List<PublicTeamGame> upcoming = allGames.stream()
                .filter(g -> inStatuses(g, UPCOMING_STATUSES))
                .sorted(Comparator.comparing(Game::getStartTime, Comparator.nullsLast(Comparator.naturalOrder())))
                .limit(UPCOMING_LIMIT)
                .map(g -> toTeamGame(g, team))
                .toList();

        List<PublicTeamGame> past = allGames.stream()
                .filter(g -> inStatuses(g, PAST_STATUSES))
                .sorted(Comparator.comparing(Game::getStartTime, Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(PAST_LIMIT)
                .map(g -> toTeamGame(g, team))
                .toList();

        return PublicTeamResponse.builder()
                .id(team.getId())
                .slug(team.getSlug())
                .name(team.getName())
                .city(team.getCity())
                .provinceState(team.getProvinceState())
                .logoUrl(team.getLogoUrl())
                .bannerUrl(team.getBannerUrl())
                .primaryColor(team.getPrimaryColor())
                .secondaryColor(team.getSecondaryColor())
                .bio(team.getBio())
                .gp(team.getGp())
                .wins(team.getWins())
                .losses(team.getLosses())
                .ties(team.getTies())
                .pts(team.getPts())
                .pf(team.getPf())
                .pa(team.getPa())
                .pd(team.getPd())
                .roster(roster)
                .upcomingGames(upcoming)
                .pastGames(past)
                .media(List.of())
                .build();
    }

    private static boolean inStatuses(Game g, Set<String> statuses) {
        return g.getStatus() != null && statuses.stream().anyMatch(s -> s.equalsIgnoreCase(g.getStatus()));
    }

    private static PublicTeamGame toTeamGame(Game g, Team team) {
        boolean isHome = g.getHomeTeam() != null && g.getHomeTeam().getId().equals(team.getId());
        Team opponent = isHome ? g.getAwayTeam() : g.getHomeTeam();
        String locationName = g.getFieldEntity() != null ? g.getFieldEntity().getName() : g.getField();
        return PublicTeamGame.builder()
                .id(g.getId())
                .opponentName(opponent == null ? null : opponent.getName())
                .opponentSlug(opponent == null ? null : opponent.getSlug())
                .status(g.getStatus())
                .kickoffAt(g.getStartTime() == null ? null : g.getStartTime().toString())
                .ownScore(isHome ? g.getHomeScore() : g.getAwayScore())
                .opponentScore(isHome ? g.getAwayScore() : g.getHomeScore())
                .location(locationName)
                .build();
    }
}
