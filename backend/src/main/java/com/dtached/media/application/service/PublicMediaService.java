package com.dtached.media.application.service;

import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.event.infrastructure.repository.EventRepository;
import com.dtached.media.api.response.PublicMediaCardResponse;
import com.dtached.media.api.response.PublicMediaPageResponse;
import com.dtached.media.domain.entity.Media;
import com.dtached.media.domain.entity.MediaTagEntityType;
import com.dtached.media.domain.entity.MediaVisibility;
import com.dtached.media.infrastructure.repository.MediaTagRepository;
import com.dtached.player.domain.entity.Player;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.infrastructure.repository.TeamRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Read-only loader for public media galleries. G.4 / issue #796.
 * Resolves entity slug → id → paginated PUBLIC-visibility media, routed
 * via the polymorphic {@link com.dtached.media.domain.entity.MediaTag} index.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PublicMediaService {

    private final MediaTagRepository mediaTagRepository;
    private final EventRepository eventRepository;
    private final TeamRepository teamRepository;
    private final PlayerRepository playerRepository;

    public PublicMediaPageResponse getEventMedia(String eventSlug, Pageable pageable) {
        TournamentEvent event = eventRepository.findBySlug(eventSlug)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "event not found"));
        return toPage(mediaTagRepository.findPublicMediaByEntity(
                MediaTagEntityType.EVENT, event.getId(), MediaVisibility.PUBLIC, pageable));
    }

    public PublicMediaPageResponse getTeamMedia(String teamSlug, Pageable pageable) {
        Team team = teamRepository.findBySlug(teamSlug)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "team not found"));
        return toPage(mediaTagRepository.findPublicMediaByEntity(
                MediaTagEntityType.TEAM, team.getId(), MediaVisibility.PUBLIC, pageable));
    }

    public PublicMediaPageResponse getPlayerMedia(String playerScoutingSlug, Pageable pageable) {
        Player player = playerRepository.findByScoutingSlugHydrated(playerScoutingSlug)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "player not found"));
        return toPage(mediaTagRepository.findPublicMediaByEntity(
                MediaTagEntityType.PLAYER, player.getId(), MediaVisibility.PUBLIC, pageable));
    }

    private static PublicMediaPageResponse toPage(Page<Media> page) {
        return PublicMediaPageResponse.builder()
                .content(page.map(PublicMediaService::toCard).getContent())
                .page(page.getNumber())
                .size(page.getSize())
                .totalElements(page.getTotalElements())
                .totalPages(page.getTotalPages())
                .build();
    }

    private static PublicMediaCardResponse toCard(Media m) {
        return PublicMediaCardResponse.builder()
                .id(m.getId())
                .url(m.getUrl())
                .type(m.getType())
                .album(m.getAlbum())
                .caption(m.getCaption())
                .publishedAt(m.getPublishedAt() == null ? null : m.getPublishedAt().toString())
                .build();
    }
}
