package com.dtached.player.api.controller;

import com.dtached.player.api.response.ScoutingProfileDTO;
import com.dtached.player.domain.entity.Player;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.team.domain.entity.Team;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * Public scouting share endpoint (issue #773, F.7).
 *
 * <p>Returns a recruiter-safe projection of a player's profile keyed by the
 * {@code scouting_slug} column (added in V83). Open to anonymous traffic —
 * SecurityConfig permits everything under {@code /api/public/**}.
 */
@RestController
@RequestMapping("/api/public/scouting")
@RequiredArgsConstructor
public class PublicScoutingController {

    private final PlayerRepository playerRepository;

    @GetMapping("/{slug}")
    public ResponseEntity<ScoutingProfileDTO> getBySlug(@PathVariable String slug) {
        return playerRepository.findByScoutingSlugHydrated(slug)
                // F.10 (#790) — only APPROVED profiles are exposed publicly.
                .filter(p -> Boolean.TRUE.equals(p.getIsPublic()))
                .map(this::toDTO)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    private ScoutingProfileDTO toDTO(Player p) {
        Team team = p.getTeam();
        return ScoutingProfileDTO.builder()
                .playerId(p.getId())
                .firstName(p.getFirstName())
                .lastName(p.getLastName())
                .photoUrl(p.getPhotoUrl())
                .position(p.getPosition())
                .height(p.getHeight())
                .weight(p.getWeight())
                .city(p.getCity())
                .province(p.getProvinceState())
                .jerseyNumber(p.getNumber())
                .bio(p.getBio())
                .videoUrl(p.getVideoUrl())
                .preferredDivision(p.getPreferredDivision())
                .schoolClub(p.getSchoolClub())
                .teamName(team != null ? team.getName() : null)
                .graduationYear(p.getGraduationYear())
                .teamHistory(p.getTeamHistory())
                .awards(p.getAwards())
                .scoutingSlug(p.getScoutingSlug())
                .build();
    }
}
