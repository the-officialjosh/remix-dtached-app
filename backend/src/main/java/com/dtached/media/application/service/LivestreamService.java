package com.dtached.media.application.service;

import com.dtached.event.domain.entity.Game;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.event.port.EventQueryPort;
import com.dtached.media.api.request.UpsertLivestreamRequest;
import com.dtached.media.api.response.LivestreamResponse;
import com.dtached.media.domain.entity.Livestream;
import com.dtached.media.domain.entity.LivestreamStatus;
import com.dtached.media.infrastructure.repository.LivestreamRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Application service for {@link Livestream} admin + public reads (issue #800).
 *
 * <p>Business rules:
 * <ul>
 *   <li>A livestream targets exactly one of {@code game} or {@code event} — both
 *     set, or both missing, is rejected with {@link IllegalArgumentException}.
 *   <li>Referenced {@code gameId} / {@code eventId} must exist (throws
 *     {@link EntityNotFoundException} otherwise) so broken FK inserts fail fast
 *     instead of surfacing as a DB constraint 500 later.
 * </ul>
 *
 * <p>Event/game existence checks go through {@link EventQueryPort} per the
 * Phase 2b ACL ({@code EventAclTest}); the FK proxy itself is obtained via
 * {@link EntityManager#getReference} so we never import
 * {@code event.infrastructure.repository..}.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class LivestreamService {

    private final LivestreamRepository livestreamRepository;
    private final EventQueryPort eventQueryPort;
    private final EntityManager entityManager;
    private final LivestreamUrlValidator urlValidator;

    @Transactional
    public LivestreamResponse create(UpsertLivestreamRequest request) {
        validateTarget(request);
        urlValidator.validate(request.getProvider(), request.getUrl());
        Livestream entity = Livestream.builder()
                .game(resolveGame(request.getGameId()))
                .event(resolveEvent(request.getEventId()))
                .provider(request.getProvider())
                .url(request.getUrl())
                .title(request.getTitle())
                .startsAt(request.getStartsAt())
                .isLive(Boolean.TRUE.equals(request.getIsLive()))
                .build();
        return toResponse(livestreamRepository.save(entity));
    }

    @Transactional
    public LivestreamResponse update(Long id, UpsertLivestreamRequest request) {
        validateTarget(request);
        urlValidator.validate(request.getProvider(), request.getUrl());
        Livestream existing = livestreamRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Livestream not found: " + id));
        existing.setGame(resolveGame(request.getGameId()));
        existing.setEvent(resolveEvent(request.getEventId()));
        existing.setProvider(request.getProvider());
        existing.setUrl(request.getUrl());
        existing.setTitle(request.getTitle());
        existing.setStartsAt(request.getStartsAt());
        if (request.getIsLive() != null) {
            existing.setIsLive(request.getIsLive());
        }
        return toResponse(livestreamRepository.save(existing));
    }

    /**
     * Advance a livestream through its lifecycle {@code SCHEDULED → LIVE → ENDED}.
     * Cancelling (SCHEDULED → ENDED) is also permitted. Any other transition
     * — including re-entering a state — is rejected with 400.
     *
     * <p>Also keeps the legacy {@code is_live} boolean in sync so existing
     * callers (public {@code findLiveNow}, frontend badges) keep working until
     * they are migrated off the flag.</p>
     */
    @Transactional
    public LivestreamResponse transitionStatus(Long id, LivestreamStatus target) {
        if (target == null) {
            throw new IllegalArgumentException("status is required");
        }
        Livestream existing = livestreamRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Livestream not found: " + id));
        LivestreamStatus current = existing.getStatus() == null
                ? LivestreamStatus.SCHEDULED : existing.getStatus();
        if (!isLegalTransition(current, target)) {
            throw new IllegalArgumentException(
                    "Illegal livestream transition: " + current + " → " + target);
        }
        existing.setStatus(target);
        existing.setIsLive(target == LivestreamStatus.LIVE);
        return toResponse(livestreamRepository.save(existing));
    }

    private static boolean isLegalTransition(LivestreamStatus from, LivestreamStatus to) {
        return switch (from) {
            case SCHEDULED -> to == LivestreamStatus.LIVE || to == LivestreamStatus.ENDED;
            case LIVE -> to == LivestreamStatus.ENDED;
            case ENDED -> false;
        };
    }

    @Transactional
    public void delete(Long id) {
        if (!livestreamRepository.existsById(id)) {
            throw new EntityNotFoundException("Livestream not found: " + id);
        }
        livestreamRepository.deleteById(id);
    }

    @Transactional(readOnly = true)
    public List<LivestreamResponse> findLiveNow() {
        return livestreamRepository.findLiveNow().stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<LivestreamResponse> findByGame(Long gameId) {
        return livestreamRepository.findByGame_IdOrderByStartsAtDesc(gameId).stream()
                .map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<LivestreamResponse> findByEvent(Long eventId) {
        return livestreamRepository.findByEvent_IdOrderByStartsAtDesc(eventId).stream()
                .map(this::toResponse).toList();
    }

    private void validateTarget(UpsertLivestreamRequest req) {
        boolean hasGame = req.getGameId() != null;
        boolean hasEvent = req.getEventId() != null;
        if (hasGame == hasEvent) {
            throw new IllegalArgumentException(
                    "Exactly one of gameId or eventId must be set");
        }
    }

    private Game resolveGame(Long id) {
        if (id == null) return null;
        if (!eventQueryPort.existsGameById(id)) {
            throw new EntityNotFoundException("Game not found: " + id);
        }
        return entityManager.getReference(Game.class, id);
    }

    private TournamentEvent resolveEvent(Long id) {
        if (id == null) return null;
        if (!eventQueryPort.existsEventById(id)) {
            throw new EntityNotFoundException("Event not found: " + id);
        }
        return entityManager.getReference(TournamentEvent.class, id);
    }

    private LivestreamResponse toResponse(Livestream l) {
        return LivestreamResponse.builder()
                .id(l.getId())
                .gameId(l.getGame() != null ? l.getGame().getId() : null)
                .eventId(l.getEvent() != null ? l.getEvent().getId() : null)
                .provider(l.getProvider())
                .url(l.getUrl())
                .title(l.getTitle())
                .startsAt(l.getStartsAt())
                .isLive(l.getIsLive())
                .status(l.getStatus())
                .createdAt(l.getCreatedAt())
                .updatedAt(l.getUpdatedAt())
                .build();
    }
}
