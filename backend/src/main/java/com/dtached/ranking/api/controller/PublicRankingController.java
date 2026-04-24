package com.dtached.ranking.api.controller;

import com.dtached.ranking.api.response.PlayerRankingEntryDTO;
import com.dtached.ranking.api.response.TeamRankingEntryDTO;
import com.dtached.ranking.application.service.RankingService;
import com.dtached.ranking.domain.enums.RankingScopeType;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Anonymous read endpoints for tournament rankings. Plan F.2 (issue #750)
 * for team rankings; F.3 (#755) for player rankings (added in the next
 * commit). Routes live under {@code /api/public/**} and emit DTOs that are
 * already free of PII — see {@link com.dtached.shared.api.dto.publicapi.PublicDtoFilter}.
 *
 * <p>Filter params (plan F.4 / issue #759): {@code scopeType}, {@code scopeRef},
 * {@code season}, {@code limit}. {@code scopeType=EVENT} + {@code scopeRef=<eventId>}
 * is the canonical query the public event page issues.
 */
@RestController
@RequestMapping("/api/public/rankings")
@RequiredArgsConstructor
public class PublicRankingController {

    private final RankingService rankingService;

    /** Latest team ranking snapshot for the given scope. */
    @GetMapping("/teams")
    public List<TeamRankingEntryDTO> teams(
            @RequestParam(name = "scopeType", defaultValue = "EVENT") RankingScopeType scopeType,
            @RequestParam("scopeRef") String scopeRef,
            @RequestParam(name = "season", required = false) Integer season,
            @RequestParam(name = "limit", required = false) Integer limit) {
        return rankingService.getTeamRankings(scopeType, scopeRef, season, limit);
    }

    /** Latest player ranking snapshot for the given scope (plan F.3 / #755). */
    @GetMapping("/players")
    public List<PlayerRankingEntryDTO> players(
            @RequestParam(name = "scopeType", defaultValue = "EVENT") RankingScopeType scopeType,
            @RequestParam("scopeRef") String scopeRef,
            @RequestParam(name = "season", required = false) Integer season,
            @RequestParam(name = "teamId", required = false) Long teamId,
            @RequestParam(name = "position", required = false) String position,
            @RequestParam(name = "limit", required = false) Integer limit) {
        return rankingService.getPlayerRankings(
                scopeType, scopeRef, season, teamId, position, limit);
    }
}
