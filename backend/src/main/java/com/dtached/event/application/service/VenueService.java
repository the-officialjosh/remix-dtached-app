package com.dtached.event.application.service;

import com.dtached.audit.application.service.AuditService;
import com.dtached.event.api.request.VenueCreateRequest;
import com.dtached.event.api.request.VenueUpdateRequest;
import com.dtached.event.api.response.VenueResponse;
import com.dtached.event.domain.entity.Venue;
import com.dtached.event.infrastructure.mapper.VenueMapper;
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
 * Admin CRUD for {@link Venue}. Uniqueness on {@code (name, location)} is
 * enforced by the {@code venues_name_location_unique} constraint added in
 * V123 — we surface a friendly {@link IllegalArgumentException} when the
 * insert violates it.
 *
 * <p>Audit logging is best-effort wrapped in try/catch per project rules
 * so a failed audit row never rolls back the caller's transaction.
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class VenueService {

    private static final String AUDIT_TYPE = "VENUE";

    private final VenueRepository venueRepository;
    private final VenueMapper venueMapper;
    private final AuditService auditService;

    public List<VenueResponse> listAll() {
        Map<Long, Long> counts = loadFieldCounts();
        return venueRepository.findAll().stream()
                .map(v -> withFieldCount(venueMapper.toResponse(v),
                        counts.getOrDefault(v.getId(), 0L)))
                .toList();
    }

    public VenueResponse getById(Long id) {
        Venue v = loadOrThrow(id);
        long count = loadFieldCounts().getOrDefault(id, 0L);
        return withFieldCount(venueMapper.toResponse(v), count);
    }

    @Transactional
    public VenueResponse create(VenueCreateRequest req) {
        Venue entity = venueMapper.toEntity(req);
        Venue saved;
        try {
            saved = venueRepository.saveAndFlush(entity);
        } catch (DataIntegrityViolationException e) {
            throw new IllegalArgumentException(
                    "Venue with that name and location already exists", e);
        }
        logSafely(saved.getId(), "CREATE", "Admin created venue: " + saved.getName());
        return withFieldCount(venueMapper.toResponse(saved), 0L);
    }

    @Transactional
    public VenueResponse update(Long id, VenueUpdateRequest req) {
        Venue entity = loadOrThrow(id);
        venueMapper.updateEntityFromRequest(req, entity);
        Venue saved;
        try {
            saved = venueRepository.saveAndFlush(entity);
        } catch (DataIntegrityViolationException e) {
            throw new IllegalArgumentException(
                    "Venue with that name and location already exists", e);
        }
        logSafely(saved.getId(), "UPDATE", "Admin updated venue: " + saved.getName());
        long count = loadFieldCounts().getOrDefault(id, 0L);
        return withFieldCount(venueMapper.toResponse(saved), count);
    }

    @Transactional
    public void softDelete(Long id) {
        Venue entity = loadOrThrow(id);
        entity.setDeletedAt(LocalDateTime.now());
        venueRepository.save(entity);
        logSafely(id, "DELETE", "Admin soft-deleted venue: " + entity.getName());
    }

    // ─── helpers ───

    private Venue loadOrThrow(Long id) {
        return venueRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Venue not found: " + id));
    }

    private Map<Long, Long> loadFieldCounts() {
        Map<Long, Long> map = new HashMap<>();
        for (Object[] row : venueRepository.countFieldsPerVenue()) {
            map.put((Long) row[0], (Long) row[1]);
        }
        return map;
    }

    private static VenueResponse withFieldCount(VenueResponse base, long count) {
        return new VenueResponse(
                base.id(), base.name(), base.location(), base.capacity(),
                base.amenities(), count, base.createdAt(), base.updatedAt());
    }

    private void logSafely(Long id, String action, String description) {
        try {
            auditService.logAction(AUDIT_TYPE, id, action, null, null, description);
        } catch (Exception e) {
            log.warn("Failed to write venue audit entry (id={}, action={}): {}",
                    id, action, e.getMessage());
        }
    }
}
