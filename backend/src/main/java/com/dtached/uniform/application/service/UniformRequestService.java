package com.dtached.uniform.application.service;

import com.dtached.audit.application.service.AuditService;
import com.dtached.auth.domain.entity.User;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.infrastructure.repository.TeamRepository;
import com.dtached.uniform.api.dto.request.RosterItemDto;
import com.dtached.uniform.api.dto.request.SaveUniformDraftRequest;
import com.dtached.uniform.domain.entity.UniformRequest;
import com.dtached.uniform.domain.entity.UniformRequestRosterItem;
import com.dtached.uniform.domain.entity.UniformRequestStatusEvent;
import com.dtached.uniform.domain.enums.UniformRequestStatus;
import com.dtached.uniform.domain.event.UniformRequestSubmitted;
import com.dtached.uniform.infrastructure.repository.UniformRequestRepository;
import com.dtached.uniform.infrastructure.repository.UniformRequestStatusEventRepository;
import com.dtached.uniform.infrastructure.repository.UniformTemplateRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
@Slf4j
@RequiredArgsConstructor
public class UniformRequestService {

    private final UniformRequestRepository requestRepo;
    private final UniformRequestStatusEventRepository eventRepo;
    private final TeamRepository teamRepo;
    private final UserRepository userRepo;
    private final UniformStatusMachine statusMachine;
    private final UniformRosterSnapshotService snapshotService;
    private final ApplicationEventPublisher publisher;
    private final AuditService auditService;
    private final UniformTemplateRepository templateRepo;

    @Transactional
    public UniformRequest getOrCreateDraft(Long teamId) {
        Optional<UniformRequest> existing = requestRepo.findCurrentDraftForTeam(teamId);
        if (existing.isPresent()) return existing.get();
        Team team = teamRepo.findById(teamId)
                .orElseThrow(() -> new EntityNotFoundException("Team not found: " + teamId));
        UniformRequest draft = UniformRequest.builder()
                .team(team)
                .status(UniformRequestStatus.DRAFT)
                .primaryColor(team.getPrimaryColor())
                .secondaryColor(team.getSecondaryColor())
                .build();
        return requestRepo.save(draft);
    }

    @Transactional(readOnly = true)
    public UniformRequest getById(Long id) {
        return requestRepo.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("UniformRequest not found: " + id));
    }

    /**
     * Same as {@link #getById(Long)} but eagerly hydrates the roster collection
     * via {@code JOIN FETCH} so callers that iterate the roster outside the
     * Hibernate session (e.g. CSV export) avoid triggering lazy loads.
     */
    @Transactional(readOnly = true)
    public UniformRequest getByIdWithRoster(Long id) {
        return requestRepo.findByIdWithRoster(id)
                .orElseThrow(() -> new EntityNotFoundException("UniformRequest not found: " + id));
    }

    @Transactional(readOnly = true)
    public List<UniformRequest> listAll() {
        return requestRepo.findAllByOrderByCreatedAtDesc();
    }

    @Transactional(readOnly = true)
    public List<UniformRequest> listByStatus(UniformRequestStatus status) {
        return requestRepo.findByStatusOrderByCreatedAtAsc(status);
    }

    /**
     * Historical (non-DRAFT) uniform requests for a team, newest first. Powers
     * the coach "my uniform orders" history listing.
     */
    @Transactional(readOnly = true)
    public List<UniformRequest> listHistoryForTeam(Long teamId) {
        return requestRepo.findHistoryForTeam(teamId);
    }

    @Transactional
    public UniformRequest submit(Long requestId, Long submittingUserId) {
        UniformRequest req = getById(requestId);
        statusMachine.assertTransition(req.getStatus(), UniformRequestStatus.PENDING);

        User submitter = userRepo.findById(submittingUserId)
                .orElseThrow(() -> new EntityNotFoundException("User not found: " + submittingUserId));

        List<UniformRequestRosterItem> snapshot = snapshotService.buildFromTeam(req, req.getTeam());
        req.getRoster().clear();
        req.getRoster().addAll(snapshot);

        UniformRequestStatus from = req.getStatus();
        req.setStatus(UniformRequestStatus.PENDING);
        req.setSubmittedBy(submitter);
        req.setSubmittedAt(LocalDateTime.now());
        UniformRequest saved = requestRepo.save(req);

        // Audit — best-effort (per CLAUDE.md audit rule)
        try {
            eventRepo.save(UniformRequestStatusEvent.builder()
                    .uniformRequest(saved)
                    .fromStatus(from)
                    .toStatus(UniformRequestStatus.PENDING)
                    .changedBy(submitter)
                    .note("Coach submitted draft")
                    .build());
        } catch (Exception e) {
            log.warn("Failed to write status event for submit of request {}: {}", requestId, e.getMessage());
        }

        publisher.publishEvent(UniformRequestSubmitted.of(saved.getId(), req.getTeam().getId(), submittingUserId));
        return saved;
    }

    @Transactional
    public UniformRequest updateDraft(Long requestId, SaveUniformDraftRequest body) {
        UniformRequest req = getById(requestId);
        if (req.getStatus() != UniformRequestStatus.DRAFT) {
            throw new IllegalStateException("Can only edit DRAFT requests; current status: " + req.getStatus());
        }
        if (body.shippingStreet() != null)   req.setShippingStreet(body.shippingStreet());
        if (body.shippingApt() != null)      req.setShippingApt(body.shippingApt());
        if (body.shippingCity() != null)     req.setShippingCity(body.shippingCity());
        if (body.shippingProvince() != null) req.setShippingProvince(body.shippingProvince());
        if (body.shippingPostal() != null)   req.setShippingPostal(body.shippingPostal());
        if (body.firstEventDate() != null)   req.setFirstEventDate(body.firstEventDate());
        if (body.neededByDate() != null)     req.setNeededByDate(body.neededByDate());
        if (body.designPath() != null)       req.setDesignPath(body.designPath());
        if (body.primaryColor() != null)     req.setPrimaryColor(body.primaryColor());
        if (body.secondaryColor() != null)   req.setSecondaryColor(body.secondaryColor());
        if (body.fontChoice() != null)       req.setFontChoice(body.fontChoice());
        if (body.namesOnBack() != null)      req.setNamesOnBack(body.namesOnBack());
        if (body.designNotes() != null)      req.setDesignNotes(body.designNotes());
        if (body.uniformTemplateId() != null) {
            templateRepo.findById(body.uniformTemplateId()).ifPresent(req::setUniformTemplate);
        }
        if (body.roster() != null) {
            req.getRoster().clear();
            for (RosterItemDto dto : body.roster()) {
                req.getRoster().add(UniformRequestRosterItem.builder()
                        .uniformRequest(req)
                        .playerName(dto.playerName())
                        .jerseyNumber(dto.jerseyNumber())
                        .jerseySize(dto.jerseySize())
                        .shortsSize(dto.shortsSize())
                        .build());
            }
        }
        return requestRepo.save(req);
    }
}
