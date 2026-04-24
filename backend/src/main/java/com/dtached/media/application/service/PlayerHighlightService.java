package com.dtached.media.application.service;

import com.dtached.media.api.request.PlayerHighlightRequest;
import com.dtached.media.api.request.PlayerHighlightUpdateRequest;
import com.dtached.media.api.response.PlayerHighlightResponse;
import com.dtached.media.domain.entity.Media;
import com.dtached.media.domain.entity.PlayerHighlight;
import com.dtached.media.infrastructure.repository.MediaRepository;
import com.dtached.media.infrastructure.repository.PlayerHighlightRepository;
import com.dtached.player.domain.entity.Player;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class PlayerHighlightService {

    private final PlayerHighlightRepository repository;
    private final PlayerRepository playerRepository;
    private final MediaRepository mediaRepository;

    @Transactional(readOnly = true)
    public List<PlayerHighlightResponse> listForPlayer(Long playerId) {
        return repository.findByPlayer_IdOrderByIsFeaturedDescOrderIndexAsc(playerId).stream()
                .map(PlayerHighlightService::toResponse)
                .toList();
    }

    @Transactional
    public PlayerHighlightResponse tagHighlight(Long playerId, PlayerHighlightRequest request) {
        if (repository.existsByPlayer_IdAndMedia_Id(playerId, request.getMediaId())) {
            throw new IllegalArgumentException(
                    "Highlight already exists for player " + playerId + " and media " + request.getMediaId());
        }
        Player player = playerRepository.findById(playerId)
                .orElseThrow(() -> new IllegalArgumentException("Player not found: " + playerId));
        Media media = mediaRepository.findById(request.getMediaId())
                .orElseThrow(() -> new IllegalArgumentException("Media not found: " + request.getMediaId()));

        PlayerHighlight saved = repository.save(PlayerHighlight.builder()
                .player(player)
                .media(media)
                .label(request.getLabel())
                .isFeatured(Boolean.TRUE.equals(request.getIsFeatured()))
                .orderIndex(request.getOrderIndex() == null ? 0 : request.getOrderIndex())
                .build());
        return toResponse(saved);
    }

    @Transactional
    public PlayerHighlightResponse update(Long highlightId, PlayerHighlightUpdateRequest request) {
        PlayerHighlight h = repository.findById(highlightId)
                .orElseThrow(() -> new IllegalArgumentException("Highlight not found: " + highlightId));
        if (request.getLabel() != null) h.setLabel(request.getLabel());
        if (request.getIsFeatured() != null) h.setIsFeatured(request.getIsFeatured());
        if (request.getOrderIndex() != null) h.setOrderIndex(request.getOrderIndex());
        return toResponse(repository.save(h));
    }

    @Transactional
    public void softDelete(Long highlightId) {
        PlayerHighlight h = repository.findById(highlightId)
                .orElseThrow(() -> new IllegalArgumentException("Highlight not found: " + highlightId));
        h.setDeletedAt(LocalDateTime.now());
        repository.save(h);
    }

    /**
     * Batch reorder by assigning the position in the incoming list as the
     * {@code order_index}. All IDs must belong to the given player; otherwise
     * rollback with no partial updates.
     */
    @Transactional
    public List<PlayerHighlightResponse> reorder(Long playerId, List<Long> highlightIds) {
        List<PlayerHighlight> existing =
                repository.findByPlayer_IdOrderByIsFeaturedDescOrderIndexAsc(playerId);
        Map<Long, PlayerHighlight> byId = new HashMap<>();
        for (PlayerHighlight h : existing) byId.put(h.getId(), h);

        for (Long id : highlightIds) {
            if (!byId.containsKey(id)) {
                throw new IllegalArgumentException(
                        "Highlight " + id + " does not belong to player " + playerId);
            }
        }

        List<PlayerHighlight> updated = new ArrayList<>();
        for (int i = 0; i < highlightIds.size(); i++) {
            PlayerHighlight h = byId.get(highlightIds.get(i));
            h.setOrderIndex(i);
            updated.add(repository.save(h));
        }
        return updated.stream().map(PlayerHighlightService::toResponse).toList();
    }

    private static PlayerHighlightResponse toResponse(PlayerHighlight h) {
        return PlayerHighlightResponse.builder()
                .id(h.getId())
                .playerId(h.getPlayer() == null ? null : h.getPlayer().getId())
                .mediaId(h.getMedia() == null ? null : h.getMedia().getId())
                .mediaUrl(h.getMedia() == null ? null : h.getMedia().getUrl())
                .label(h.getLabel() == null ? null : h.getLabel().name())
                .isFeatured(Boolean.TRUE.equals(h.getIsFeatured()))
                .orderIndex(h.getOrderIndex() == null ? 0 : h.getOrderIndex())
                .build();
    }
}
