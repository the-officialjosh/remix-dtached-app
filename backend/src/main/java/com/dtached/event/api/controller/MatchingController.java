package com.dtached.event.api.controller;

import com.dtached.player.domain.entity.PlayerInterest;
import com.dtached.event.application.service.MatchingService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import com.dtached.player.domain.entity.Player;

@RestController
@RequestMapping("/api/interests")
@RequiredArgsConstructor
public class MatchingController {

    private final MatchingService matchingService;

    /** Coach expresses interest in a free agent */
    @PostMapping("/team/{teamId}/player/{playerId}")
    @PreAuthorize("hasAnyRole('COACH', 'TEAM_MANAGER')")
    public ResponseEntity<?> teamLikesPlayer(
            @PathVariable Long teamId,
            @PathVariable Long playerId,
            Authentication auth
    ) {
        PlayerInterest interest = matchingService.teamLikesPlayer(auth.getName(), teamId, playerId);
        return ResponseEntity.ok(Map.of(
                "message", "Interest expressed",
                "status", interest.getStatus(),
                "id", interest.getId()
        ));
    }

    /** Player expresses interest in a team */
    @PostMapping("/player/team/{teamId}")
    @PreAuthorize("hasRole('PLAYER')")
    public ResponseEntity<?> playerLikesTeam(@PathVariable Long teamId, Authentication auth) {
        PlayerInterest interest = matchingService.playerLikesTeamByEmail(auth.getName(), teamId);
        return ResponseEntity.ok(Map.of(
                "message", "Interest expressed",
                "status", interest.getStatus(),
                "id", interest.getId()
        ));
    }

    /** Get my interests (sent/received) */
    @GetMapping("/my")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<List<PlayerInterest>> getMyInterests(Authentication auth) {
        return ResponseEntity.ok(matchingService.getPlayerInterestsByEmail(auth.getName()));
    }

    /** Get interests for a team (coach view) */
    @GetMapping("/team/{teamId}")
    @PreAuthorize("hasAnyRole('COACH', 'TEAM_MANAGER')")
    public ResponseEntity<List<PlayerInterest>> getTeamInterests(@PathVariable Long teamId, Authentication auth) {
        return ResponseEntity.ok(matchingService.getTeamInterests(auth.getName(), teamId));
    }
}
