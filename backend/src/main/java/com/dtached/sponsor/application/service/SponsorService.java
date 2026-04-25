package com.dtached.sponsor.application.service;

import com.dtached.audit.application.service.AuditService;
import com.dtached.sponsor.api.dto.request.SponsorCreateRequest;
import com.dtached.sponsor.api.dto.request.SponsorUpdateRequest;
import com.dtached.sponsor.api.dto.response.SponsorResponse;
import com.dtached.sponsor.domain.entity.Sponsor;
import com.dtached.sponsor.infrastructure.mapper.SponsorMapper;
import com.dtached.sponsor.infrastructure.repository.SponsorRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

/**
 * Admin-facing CRUD for {@link Sponsor}. All methods are executed with the
 * {@link Transactional#readOnly() readOnly} hint at class level; mutating
 * methods re-declare {@code @Transactional} to open a writable tx.
 *
 * <p>Audit logging is best-effort — {@link AuditService#logAction} already
 * swallows {@link org.springframework.dao.DataAccessException}, but we wrap
 * the call in defensive {@code try/catch} so any other runtime error (e.g.
 * serialization) cannot roll back the caller's mutation.
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class SponsorService {

    private static final String AUDIT_TYPE = "SPONSOR";

    private final SponsorRepository sponsorRepository;
    private final SponsorMapper sponsorMapper;
    private final AuditService auditService;

    /**
     * Returns every non-soft-deleted sponsor (active and inactive) ordered
     * by name. Admin UI needs to see inactive sponsors too so they can
     * reactivate them.
     */
    public List<SponsorResponse> listAll() {
        List<Sponsor> all = sponsorRepository.findAll().stream()
                .sorted(Comparator.comparing(
                        Sponsor::getName,
                        Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)))
                .toList();
        return sponsorMapper.toResponseList(all);
    }

    /**
     * Fetch a single sponsor by id, or throw {@link EntityNotFoundException}
     * if it's missing or soft-deleted.
     */
    public SponsorResponse getById(Long id) {
        return sponsorMapper.toResponse(loadOrThrow(id));
    }

    @Transactional
    public SponsorResponse create(SponsorCreateRequest req) {
        Sponsor entity = sponsorMapper.toEntity(req);
        if (entity.getIsActive() == null) {
            entity.setIsActive(req.isActive() != null ? req.isActive() : Boolean.TRUE);
        }
        Sponsor saved = sponsorRepository.save(entity);
        logSafely(saved.getId(), "CREATE", "Admin created sponsor: " + saved.getName());
        return sponsorMapper.toResponse(saved);
    }

    @Transactional
    public SponsorResponse update(Long id, SponsorUpdateRequest req) {
        Sponsor entity = loadOrThrow(id);
        sponsorMapper.updateEntityFromRequest(req, entity);
        Sponsor saved = sponsorRepository.save(entity);
        logSafely(saved.getId(), "UPDATE", "Admin updated sponsor: " + saved.getName());
        return sponsorMapper.toResponse(saved);
    }

    @Transactional
    public void softDelete(Long id) {
        Sponsor entity = loadOrThrow(id);
        entity.setDeletedAt(LocalDateTime.now());
        sponsorRepository.save(entity);
        logSafely(id, "DELETE", "Admin soft-deleted sponsor: " + entity.getName());
    }

    // ─── helpers ───

    private Sponsor loadOrThrow(Long id) {
        return sponsorRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Sponsor not found: " + id));
    }

    /**
     * Audit is observability only — never let a failure here roll back the
     * caller's transaction. {@link AuditService#logAction} already catches
     * {@link org.springframework.dao.DataAccessException}; this wrapper
     * defends against any other unexpected runtime.
     */
    private void logSafely(Long id, String action, String description) {
        try {
            auditService.logAction(AUDIT_TYPE, id, action, null, null, description);
        } catch (Exception e) {
            log.warn("Failed to write sponsor audit entry (id={}, action={}): {}",
                    id, action, e.getMessage());
        }
    }
}
