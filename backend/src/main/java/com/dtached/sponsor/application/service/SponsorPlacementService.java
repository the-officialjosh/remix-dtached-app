package com.dtached.sponsor.application.service;

import com.dtached.audit.application.service.AuditService;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.event.infrastructure.repository.EventRepository;
import com.dtached.sponsor.api.dto.request.SponsorPlacementCreateRequest;
import com.dtached.sponsor.api.dto.request.SponsorPlacementUpdateRequest;
import com.dtached.sponsor.api.dto.response.PublicSponsorResponse;
import com.dtached.sponsor.api.dto.response.SponsorPlacementResponse;
import com.dtached.sponsor.domain.entity.Sponsor;
import com.dtached.sponsor.domain.entity.SponsorPlacement;
import com.dtached.sponsor.infrastructure.mapper.SponsorPlacementMapper;
import com.dtached.sponsor.infrastructure.repository.SponsorPlacementRepository;
import com.dtached.sponsor.infrastructure.repository.SponsorRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Admin-facing CRUD for {@link SponsorPlacement} plus the public read endpoint
 * consumed by event pages. Mirrors the pattern in
 * {@link SponsorService}: class-level {@code readOnly}, mutating methods
 * re-declare {@code @Transactional}, audit logging wrapped in try/catch so
 * audit failures never roll back the caller's mutation.
 *
 * <p>The admin list surfaces every placement (including expired and
 * not-yet-active) so admins can edit them. The public
 * {@link #listPublicByEventSlug} endpoint filters at the SQL layer to
 * placements whose active window contains "now" and whose sponsor is
 * active — see
 * {@link SponsorPlacementRepository#findActiveByEventIdWithSponsor}.
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class SponsorPlacementService {

    private static final String AUDIT_TYPE = "SPONSOR_PLACEMENT";

    private final SponsorPlacementRepository placementRepository;
    private final SponsorRepository sponsorRepository;
    private final EventRepository eventRepository;
    private final SponsorPlacementMapper placementMapper;
    private final AuditService auditService;
    private final SponsorSlotConfigService slotConfigService;

    // ─── admin ───

    /**
     * All placements for the given event (admin view). Includes inactive /
     * expired / not-yet-active placements — the admin wants to see and edit
     * them all.
     */
    public List<SponsorPlacementResponse> listByEvent(Long eventId) {
        List<SponsorPlacement> placements = placementRepository.findByEventIdWithSponsor(eventId);
        return placementMapper.toResponseList(placements);
    }

    @Transactional
    public SponsorPlacementResponse create(SponsorPlacementCreateRequest req) {
        Sponsor sponsor = sponsorRepository.findById(req.sponsorId())
                .orElseThrow(() -> new EntityNotFoundException(
                        "Sponsor not found: " + req.sponsorId()));
        TournamentEvent event = eventRepository.findById(req.eventId())
                .orElseThrow(() -> new EntityNotFoundException(
                        "Event not found: " + req.eventId()));

        // Permissive: allow creating placements for inactive sponsors so
        // admins can stage campaigns ahead of re-activation. The public
        // endpoint will eventually filter via is_active at the sponsor level
        // (deferred to a later pass if needed).

        // J.5 (#842) max-per-slot enforcement: the cap lives in
        // sponsor_slot_config and is configurable by admins. Reject the
        // create when the live (event, slot) count is at the cap. Soft-
        // deleted placements are excluded by the entity-level @SQLRestriction
        // so the count reflects the renderable set.
        long current = placementRepository.countByEventIdAndSlot(req.eventId(), req.slot());
        int max = slotConfigService.getMaxPlacements(req.slot());
        if (current >= max) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Slot " + req.slot() + " already has " + current
                            + " placement(s) on event " + req.eventId()
                            + "; configured max is " + max + ".");
        }

        SponsorPlacement entity = SponsorPlacement.builder()
                .sponsor(sponsor)
                .event(event)
                .slot(req.slot())
                .activeFrom(req.activeFrom())
                .activeTo(req.activeTo())
                .clickCount(0L)
                .build();
        SponsorPlacement saved = placementRepository.save(entity);
        logSafely(saved.getId(), "CREATE",
                "Admin created sponsor placement: sponsor=" + sponsor.getName()
                        + ", event=" + event.getId() + ", slot=" + req.slot());
        return placementMapper.toResponse(saved);
    }

    @Transactional
    public SponsorPlacementResponse update(Long id, SponsorPlacementUpdateRequest req) {
        SponsorPlacement entity = loadOrThrow(id);
        placementMapper.updateEntityFromRequest(req, entity);
        SponsorPlacement saved = placementRepository.save(entity);
        logSafely(saved.getId(), "UPDATE",
                "Admin updated sponsor placement id=" + saved.getId());
        return placementMapper.toResponse(saved);
    }

    @Transactional
    public void softDelete(Long id) {
        SponsorPlacement entity = loadOrThrow(id);
        entity.setDeletedAt(LocalDateTime.now());
        placementRepository.save(entity);
        logSafely(id, "DELETE",
                "Admin soft-deleted sponsor placement id=" + id);
    }

    // ─── public ───

    /**
     * Public listing of placements for an event, resolved by slug. Returns
     * the minimal {@link PublicSponsorResponse} shape. Filters to placements
     * whose active window contains "now" and whose sponsor is marked active —
     * see {@link SponsorPlacementRepository#findActiveByEventIdWithSponsor}.
     */
    public List<PublicSponsorResponse> listPublicByEventSlug(String eventSlug) {
        TournamentEvent event = eventRepository.findBySlug(eventSlug)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Event not found for slug: " + eventSlug));
        List<SponsorPlacement> placements =
                placementRepository.findActiveByEventIdWithSponsor(
                        event.getId(), LocalDateTime.now());
        return placementMapper.toPublicResponseList(placements);
    }

    // ─── helpers ───

    private SponsorPlacement loadOrThrow(Long id) {
        return placementRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException(
                        "SponsorPlacement not found: " + id));
    }

    /**
     * Audit is observability only — never let a failure here roll back the
     * caller's transaction. Mirrors {@link SponsorService#logSafely}.
     */
    private void logSafely(Long id, String action, String description) {
        try {
            auditService.logAction(AUDIT_TYPE, id, action, null, null, description);
        } catch (Exception e) {
            log.warn("Failed to write sponsor-placement audit entry (id={}, action={}): {}",
                    id, action, e.getMessage());
        }
    }
}
