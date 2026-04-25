package com.dtached.sponsor.application.service;

import com.dtached.audit.application.service.AuditService;
import com.dtached.sponsor.api.dto.request.SponsorSlotConfigUpdateRequest;
import com.dtached.sponsor.api.dto.response.SponsorSlotConfigResponse;
import com.dtached.sponsor.domain.entity.SponsorSlotConfig;
import com.dtached.sponsor.domain.enums.SponsorSlot;
import com.dtached.sponsor.infrastructure.mapper.SponsorSlotConfigMapper;
import com.dtached.sponsor.infrastructure.repository.SponsorSlotConfigRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;

/**
 * Admin-facing read/update for the per-slot
 * {@link SponsorSlotConfig#getMaxPlacements() maxPlacements} cap. Rows are
 * seeded once by V120 and only ever {@code UPDATE}d here — no create/delete.
 *
 * <p>Mirrors {@link SponsorService} and {@link SponsorPlacementService}:
 * class-level {@code readOnly}, mutating methods re-declare
 * {@code @Transactional}, audit log wrapped in try/catch so audit failures
 * never roll back the caller's mutation.
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class SponsorSlotConfigService {

    private static final String AUDIT_TYPE = "SPONSOR_SLOT_CONFIG";

    private final SponsorSlotConfigRepository repository;
    private final SponsorSlotConfigMapper mapper;
    private final AuditService auditService;

    /**
     * Returns every seeded slot config, ordered by enum declaration order so
     * the admin UI can render them in a stable layout regardless of insertion
     * order in the DB.
     */
    public List<SponsorSlotConfigResponse> listAll() {
        List<SponsorSlotConfig> rows = repository.findAll().stream()
                .sorted(Comparator.comparingInt(c -> c.getSlot().ordinal()))
                .toList();
        return mapper.toResponseList(rows);
    }

    /**
     * Look up the cap for a slot. Used by
     * {@link SponsorPlacementService#create} for max-per-slot enforcement.
     * Returns {@link Integer#MAX_VALUE} if the row is missing — never block
     * a legitimate placement just because the seed row went sideways.
     */
    public int getMaxPlacements(SponsorSlot slot) {
        return repository.findBySlot(slot)
                .map(SponsorSlotConfig::getMaxPlacements)
                .orElse(Integer.MAX_VALUE);
    }

    @Transactional
    public SponsorSlotConfigResponse update(SponsorSlot slot,
                                            SponsorSlotConfigUpdateRequest req) {
        SponsorSlotConfig entity = repository.findBySlot(slot)
                .orElseThrow(() -> new EntityNotFoundException(
                        "SponsorSlotConfig not found for slot: " + slot));
        int previous = entity.getMaxPlacements();
        entity.setMaxPlacements(req.maxPlacements());
        SponsorSlotConfig saved = repository.save(entity);
        logSafely(saved.getId(), "UPDATE",
                "Admin updated sponsor slot config " + slot
                        + ": maxPlacements " + previous + " → " + req.maxPlacements());
        return mapper.toResponse(saved);
    }

    private void logSafely(Long id, String action, String description) {
        try {
            auditService.logAction(AUDIT_TYPE, id, action, null, null, description);
        } catch (Exception e) {
            log.warn("Failed to write sponsor-slot-config audit entry (id={}, action={}): {}",
                    id, action, e.getMessage());
        }
    }
}
