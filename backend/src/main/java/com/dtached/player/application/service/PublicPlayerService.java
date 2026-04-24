package com.dtached.player.application.service;

import com.dtached.player.api.response.PublicPlayerResponse;
import com.dtached.player.api.response.PublicPlayerResponse.PublicPlayerTeam;
import com.dtached.player.domain.entity.Player;
import com.dtached.player.domain.entity.PlayerPrivacy;
import com.dtached.player.infrastructure.repository.PlayerPrivacyRepository;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.shared.api.dto.publicapi.PublicDtoFilter;
import com.dtached.team.domain.entity.Team;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/**
 * Read-only aggregate loader for {@code GET /api/public/players/{scoutingSlug}}.
 * Applies {@link PublicDtoFilter} privacy masking to every gated field; when
 * the player has no {@link PlayerPrivacy} row the filter treats them as a
 * minor and hides everything (master plan §13 decision 5).
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PublicPlayerService {

    private final PlayerRepository playerRepository;
    private final PlayerPrivacyRepository privacyRepository;

    public PublicPlayerResponse getBySlug(String scoutingSlug) {
        // Use the hydrated variant (LEFT JOIN FETCH p.team) so reading
        // player.getTeam() below does not trigger a second SELECT.
        Player player = playerRepository.findByScoutingSlugHydrated(scoutingSlug)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "player not found"));

        // Privacy row may not exist yet — PublicDtoFilter treats null as "minor / hide everything".
        PlayerPrivacy privacy = privacyRepository.findByPlayerId(player.getId()).orElse(null);

        Team team = player.getTeam();
        PublicPlayerTeam teamDto = team == null ? null : PublicPlayerTeam.builder()
                .id(team.getId())
                .slug(team.getSlug())
                .name(team.getName())
                .logoUrl(team.getLogoUrl())
                .build();

        String maskedCity = PublicDtoFilter.maskedCity(player, privacy);
        // province_state is tied to city for disclosure — if city is hidden, hide province too
        String provinceState = maskedCity == null ? null : player.getProvinceState();

        return PublicPlayerResponse.builder()
                .id(player.getId())
                .scoutingSlug(player.getScoutingSlug())
                .firstName(player.getFirstName())
                .lastName(player.getLastName())
                .position(player.getPosition())
                .teamPosition(player.getTeamPosition())
                .number(player.getNumber())
                .photoUrl(player.getPhotoUrl())
                .videoUrl(player.getVideoUrl())
                .bio(player.getBio())
                .preferredDivision(player.getPreferredDivision() == null ? null : player.getPreferredDivision().name())
                .schoolClub(player.getSchoolClub())
                .openToOffers(player.getOpenToOffers())
                .verified(Boolean.TRUE.equals(player.getIsVerified()))
                .dob(PublicDtoFilter.maskedDob(player, privacy))
                .city(maskedCity)
                .provinceState(provinceState)
                .height(PublicDtoFilter.maskedHeight(player, privacy))
                .weight(PublicDtoFilter.maskedWeight(player, privacy))
                .team(teamDto)
                .careerStats(List.of())
                .highlights(List.of())
                .build();
    }
}
