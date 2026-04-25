package com.dtached.event.application.service;

import com.dtached.audit.application.service.AuditService;
import com.dtached.event.api.request.FieldBulkConditionUpdateRequest;
import com.dtached.event.api.request.FieldVenueCreateRequest;
import com.dtached.event.api.request.FieldVenueUpdateRequest;
import com.dtached.event.api.response.FieldVenueResponse;
import com.dtached.event.domain.entity.Field;
import com.dtached.event.domain.entity.FieldCondition;
import com.dtached.event.domain.entity.Venue;
import com.dtached.event.infrastructure.mapper.FieldVenueMapper;
import com.dtached.event.infrastructure.repository.FieldRepository;
import com.dtached.event.infrastructure.repository.VenueRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Admin CRUD for venue-scoped {@link Field}s plus the bulk-condition
 * update used by venue staff after rain / inspections. Distinct from any
 * legacy event-scoped Field service so existing callers keep working.
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class FieldVenueService {

    private static final String AUDIT_TYPE = "FIELD";

    private final FieldRepository fieldRepository;
    private final VenueRepository venueRepository;
    private final FieldVenueMapper fieldMapper;
    private final AuditService auditService;

    public List<FieldVenueResponse> listByVenue(Long venueId) {
        return fieldRepository.findByVenueIdOrderByFieldNumberAsc(venueId).stream()
                .map(fieldMapper::toResponse)
                .toList();
    }

    public FieldVenueResponse getById(Long id) {
        return fieldMapper.toResponse(loadOrThrow(id));
    }

    @Transactional
    public FieldVenueResponse create(FieldVenueCreateRequest req) {
        Venue venue = venueRepository.findById(req.venueId())
                .orElseThrow(() -> new EntityNotFoundException("Venue not found: " + req.venueId()));

        Field entity = Field.builder()
                .venue(venue)
                .name(req.name())
                .fieldNumber(req.fieldNumber())
                .fieldCondition(req.fieldCondition())
                .capacity(req.capacity())
                .surfaceType(req.surfaceType() != null ? req.surfaceType() : "GRASS")
                .status("AVAILABLE")
                .build();

        Field saved;
        try {
            saved = fieldRepository.saveAndFlush(entity);
        } catch (DataIntegrityViolationException e) {
            throw new IllegalArgumentException(
                    "Field number " + req.fieldNumber()
                            + " already in use at this venue", e);
        }
        logSafely(saved.getId(), "CREATE",
                "Admin created field '" + saved.getName() + "' at venue " + venue.getId());
        return fieldMapper.toResponse(saved);
    }

    @Transactional
    public FieldVenueResponse update(Long id, FieldVenueUpdateRequest req) {
        Field entity = loadOrThrow(id);
        boolean conditionChanged = req.fieldCondition() != null
                && req.fieldCondition() != entity.getFieldCondition();
        fieldMapper.updateEntityFromRequest(req, entity);
        if (conditionChanged) {
            entity.setLastConditionUpdateAt(LocalDateTime.now());
        }
        Field saved;
        try {
            saved = fieldRepository.saveAndFlush(entity);
        } catch (DataIntegrityViolationException e) {
            throw new IllegalArgumentException(
                    "Field number conflict at this venue", e);
        }
        logSafely(saved.getId(), "UPDATE", "Admin updated field: " + saved.getName());
        return fieldMapper.toResponse(saved);
    }

    @Transactional
    public void softDelete(Long id) {
        Field entity = loadOrThrow(id);
        entity.setDeletedAt(LocalDateTime.now());
        fieldRepository.save(entity);
        logSafely(id, "DELETE", "Admin soft-deleted field: " + entity.getName());
    }

    /**
     * Apply one condition (and optional weather snapshot) to many fields
     * atomically. One audit row written per affected field — staff can
     * later trace "every field went FAIR at 14:02 because of rain". The
     * whole batch shares one transaction; partial-failure semantics are
     * "all-or-nothing".
     */
    @Transactional
    public List<FieldVenueResponse> bulkUpdateCondition(FieldBulkConditionUpdateRequest req) {
        List<Field> fields = fieldRepository.findAllById(req.fieldIds());
        if (fields.size() != req.fieldIds().size()) {
            throw new EntityNotFoundException(
                    "One or more fields not found in: " + req.fieldIds());
        }
        LocalDateTime now = LocalDateTime.now();
        FieldCondition condition = req.condition();
        for (Field f : fields) {
            f.setFieldCondition(condition);
            f.setWeatherTempCelsius(req.weatherTempCelsius());
            f.setWeatherHumidityPct(req.weatherHumidityPct());
            f.setLastConditionUpdateAt(now);
        }
        List<Field> saved = fieldRepository.saveAll(fields);

        Map<String, Object> previous = new HashMap<>();
        previous.put("reason", req.reason());
        for (Field f : saved) {
            try {
                auditService.logAction(AUDIT_TYPE, f.getId(), "BULK_CONDITION", null, previous,
                        "Bulk condition set to " + condition.name()
                                + (req.reason() != null ? " — " + req.reason() : ""));
            } catch (Exception e) {
                log.warn("Failed to write field bulk audit entry (id={}): {}",
                        f.getId(), e.getMessage());
            }
        }
        return saved.stream().map(fieldMapper::toResponse).toList();
    }

    // ─── helpers ───

    private Field loadOrThrow(Long id) {
        return fieldRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Field not found: " + id));
    }

    private void logSafely(Long id, String action, String description) {
        try {
            auditService.logAction(AUDIT_TYPE, id, action, null, null, description);
        } catch (Exception e) {
            log.warn("Failed to write field audit entry (id={}, action={}): {}",
                    id, action, e.getMessage());
        }
    }
}
