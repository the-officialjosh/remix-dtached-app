package com.dtached.ranking.application.service;

import com.dtached.audit.application.service.AuditService;
import com.dtached.ranking.api.request.RankingOverrideRequest;
import com.dtached.ranking.api.response.RankingOverrideDTO;
import com.dtached.ranking.domain.entity.RankingOverride;
import com.dtached.ranking.domain.enums.RankingScopeType;
import com.dtached.ranking.domain.enums.RankingSubjectType;
import com.dtached.ranking.infrastructure.repository.RankingOverrideRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Admin-side writes + reads for manual rank overrides. Plan F.6 — issue #767.
 *
 * <p>Create is upsert: re-issuing an override for the same (scope, subject)
 * updates the existing row. The old row is soft-deleted and replaced so the
 * audit feed retains prior decisions. Delete is also soft so an operator's
 * original reasoning survives a rollback.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RankingOverrideService {

    private static final String AUDIT_ENTITY = "RANKING_OVERRIDE";

    private final RankingOverrideRepository rankingOverrideRepository;
    private final AuditService auditService;

    @Transactional
    public RankingOverrideDTO createOrReplace(RankingOverrideRequest req, Long performedBy) {
        Optional<RankingOverride> existing = rankingOverrideRepository.findActiveForSubject(
                req.getScopeType(), req.getScopeRef(), req.getSeason(),
                req.getSubjectType(), req.getSubjectId());

        existing.ifPresent(prior -> {
            prior.setDeletedAt(LocalDateTime.now());
            rankingOverrideRepository.save(prior);
            auditService.logAction(AUDIT_ENTITY, prior.getId(), "REPLACE", performedBy,
                    snapshotOf(prior),
                    "Replaced rank override for " + prior.getSubjectType() + " #"
                            + prior.getSubjectId() + " (was #" + prior.getOverrideRank() + ")");
        });

        RankingOverride saved = rankingOverrideRepository.save(RankingOverride.builder()
                .scopeType(req.getScopeType())
                .scopeRef(req.getScopeRef())
                .season(req.getSeason())
                .subjectType(req.getSubjectType())
                .subjectId(req.getSubjectId())
                .overrideRank(req.getOverrideRank())
                .reason(req.getReason())
                .createdBy(performedBy)
                .build());

        auditService.logAction(AUDIT_ENTITY, saved.getId(), "CREATE", performedBy,
                snapshotOf(saved),
                "Set " + saved.getSubjectType() + " #" + saved.getSubjectId()
                        + " to rank #" + saved.getOverrideRank() + " — " + saved.getReason());
        return toDto(saved);
    }

    @Transactional
    public boolean softDelete(Long overrideId, Long performedBy) {
        Optional<RankingOverride> hit = rankingOverrideRepository.findById(overrideId);
        if (hit.isEmpty() || hit.get().getDeletedAt() != null) return false;
        RankingOverride o = hit.get();
        o.setDeletedAt(LocalDateTime.now());
        rankingOverrideRepository.save(o);
        auditService.logAction(AUDIT_ENTITY, o.getId(), "DELETE", performedBy,
                snapshotOf(o),
                "Removed rank override for " + o.getSubjectType() + " #" + o.getSubjectId());
        return true;
    }

    @Transactional(readOnly = true)
    public List<RankingOverrideDTO> listInScope(
            RankingScopeType scopeType, String scopeRef, Integer season) {
        return rankingOverrideRepository.findActiveInScope(scopeType, scopeRef, season)
                .stream().map(this::toDto).toList();
    }

    /**
     * Keyed view used by {@link RankingService} at read time. Key is
     * {@code subjectType:subjectId} so the apply step can look up an override
     * without scanning.
     */
    @Transactional(readOnly = true)
    public Map<String, Integer> overrideMap(
            RankingScopeType scopeType, String scopeRef, Integer season,
            RankingSubjectType subjectType) {
        return rankingOverrideRepository.findActiveInScope(scopeType, scopeRef, season).stream()
                .filter(o -> o.getSubjectType() == subjectType)
                .collect(java.util.stream.Collectors.toMap(
                        o -> o.getSubjectType() + ":" + o.getSubjectId(),
                        RankingOverride::getOverrideRank,
                        (a, b) -> a));
    }

    private RankingOverrideDTO toDto(RankingOverride o) {
        return RankingOverrideDTO.builder()
                .id(o.getId())
                .scopeType(o.getScopeType())
                .scopeRef(o.getScopeRef())
                .season(o.getSeason())
                .subjectType(o.getSubjectType())
                .subjectId(o.getSubjectId())
                .overrideRank(o.getOverrideRank())
                .reason(o.getReason())
                .createdBy(o.getCreatedBy())
                .createdAt(o.getCreatedAt())
                .build();
    }

    private Map<String, Object> snapshotOf(RankingOverride o) {
        return auditService.buildSnapshot(
                "scopeType", String.valueOf(o.getScopeType()),
                "scopeRef", o.getScopeRef(),
                "season", o.getSeason(),
                "subjectType", String.valueOf(o.getSubjectType()),
                "subjectId", o.getSubjectId(),
                "overrideRank", o.getOverrideRank(),
                "reason", o.getReason());
    }
}
