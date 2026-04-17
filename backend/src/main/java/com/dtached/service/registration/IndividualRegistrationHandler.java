package com.dtached.service.registration;

import com.dtached.model.*;
import com.dtached.model.enums.UserRole;
import com.dtached.repository.*;
import com.dtached.service.AuditService;
import com.dtached.service.EmailService;
import com.dtached.service.TeamAuthorizationHelper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Individual-side of {@link RegistrationService}. Owns the
 * {@link PlayerEventRegistrationRepository} ({@code player_event_registrations} table).
 *
 * <p>Package-private: callers should go through {@link RegistrationService}, not here.
 */
@Component
@RequiredArgsConstructor
@Slf4j
class IndividualRegistrationHandler {

    private final EventRepository eventRepository;
    private final EventDivisionRepository divisionRepository;
    private final PlayerEventRegistrationRepository playerRegRepository;
    private final EventPackageRepository packageRepository;
    private final PlayerRepository playerRepository;
    private final TeamAuthorizationHelper authHelper;
    private final EmailService emailService;
    private final AuditService auditService;

    // ========== register ==========

    RegistrationView.IndividualView register(RegistrationIntent.IndividualIntent intent,
                                             String actorEmail) {
        TournamentEvent event = eventRepository.findById(intent.eventId())
                .orElseThrow(() -> new IllegalStateException("Event not found"));

        // Individuals are not capacity-gated — pass 0 so the maxTeams check only trips for
        // the published/deadline conditions.
        RegistrationEventGuards.validateOpenForRegistration(event, 0);

        User user = authHelper.requireUser(actorEmail);

        playerRegRepository.findByEventIdAndUserId(event.getId(), user.getId()).ifPresent(r -> {
            throw new IllegalStateException("You are already registered for this event");
        });

        Player profile = playerRepository.findFirstByUserId(user.getId()).orElse(null);

        EventDivision division = resolveDivision(intent.divisionId());
        EventPackage pkg = resolvePlayerPackage(intent.packageId(), event.getId());

        PlayerEventRegistration reg = PlayerEventRegistration.builder()
                .event(event)
                .player(profile)
                .user(user)
                .division(division)
                .eventPackage(pkg)
                .status(RegistrationStatusMachine.PENDING)
                .jerseySize(intent.jerseySize())
                .shortsSize(intent.shortsSize())
                .teamName(intent.teamName())
                .category(intent.category())
                .hasTeam(intent.hasTeam() != null ? intent.hasTeam() : false)
                .videoUrl(intent.videoUrl())
                .paymentStatus("TEAM_MANAGED")
                .notes(intent.notes())
                .build();

        return RegistrationViewMapper.toIndividualView(playerRegRepository.save(reg));
    }

    // ========== update ==========

    RegistrationView.IndividualView update(Long registrationId,
                                           RegistrationIntent.IndividualIntent intent,
                                           String actorEmail) {
        PlayerEventRegistration reg = playerRegRepository.findById(registrationId)
                .orElseThrow(() -> new IllegalStateException("Registration not found"));

        User actor = authHelper.requireUser(actorEmail);
        requireOwnerOrAdmin(actor, reg);

        if (intent.divisionId() != null) {
            reg.setDivision(resolveDivision(intent.divisionId()));
        }
        if (intent.packageId() != null) {
            reg.setEventPackage(resolvePlayerPackage(intent.packageId(), reg.getEvent().getId()));
        }
        if (intent.jerseySize() != null) reg.setJerseySize(intent.jerseySize());
        if (intent.shortsSize() != null) reg.setShortsSize(intent.shortsSize());
        if (intent.teamName() != null) reg.setTeamName(intent.teamName());
        if (intent.category() != null) reg.setCategory(intent.category());
        if (intent.hasTeam() != null) reg.setHasTeam(intent.hasTeam());
        if (intent.videoUrl() != null) reg.setVideoUrl(intent.videoUrl());
        if (intent.notes() != null) reg.setNotes(intent.notes());

        return RegistrationViewMapper.toIndividualView(playerRegRepository.save(reg));
    }

    // ========== transition ==========

    RegistrationView.IndividualView transition(Long registrationId,
                                               String newStatus,
                                               String actorEmail) {
        PlayerEventRegistration reg = playerRegRepository.findById(registrationId)
                .orElseThrow(() -> new IllegalStateException("Registration not found"));

        requireAdmin(actorEmail);
        RegistrationStatusMachine.requireLegalTransition(reg.getStatus(), newStatus);
        reg.setStatus(newStatus);

        PlayerEventRegistration saved = playerRegRepository.save(reg);

        // Notify player (log-only on failure — never abort the transaction).
        notifyPlayerSafe(saved);

        return RegistrationViewMapper.toIndividualView(saved);
    }

    // ========== cancel ==========

    void cancel(Long registrationId, String actorEmail) {
        PlayerEventRegistration reg = playerRegRepository.findById(registrationId)
                .orElseThrow(() -> new IllegalStateException("Registration not found"));

        User actor = authHelper.requireUser(actorEmail);
        requireOwnerOrAdmin(actor, reg);

        RegistrationStatusMachine.requireLegalTransition(
                reg.getStatus(), RegistrationStatusMachine.CANCELLED);
        reg.setStatus(RegistrationStatusMachine.CANCELLED);
        playerRegRepository.save(reg);
    }

    // ========== read ==========

    Optional<RegistrationView.IndividualView> find(Long registrationId) {
        return playerRegRepository.findById(registrationId)
                .map(RegistrationViewMapper::toIndividualView);
    }

    List<RegistrationView.IndividualView> listForEvent(Long eventId) {
        return playerRegRepository.findByEventId(eventId).stream()
                .map(RegistrationViewMapper::toIndividualView)
                .toList();
    }

    List<RegistrationView.IndividualView> listForUser(Long userId) {
        return playerRegRepository.findByUserId(userId).stream()
                .map(RegistrationViewMapper::toIndividualView)
                .toList();
    }

    long countForEvent(Long eventId) {
        return playerRegRepository.countByEventId(eventId);
    }

    // ========== helpers ==========

    private void requireOwnerOrAdmin(User actor, PlayerEventRegistration reg) {
        if (actor.getRole() == UserRole.ADMIN) return;
        Long ownerId = reg.getUser() != null ? reg.getUser().getId() : null;
        if (ownerId == null || !Objects.equals(ownerId, actor.getId())) {
            throw new AccessDeniedException(
                    "Only the registration owner or an administrator can modify this registration");
        }
    }

    private void requireAdmin(String email) {
        if (authHelper.requireUser(email).getRole() != UserRole.ADMIN) {
            throw new AccessDeniedException("Only administrators can perform this action");
        }
    }

    private EventDivision resolveDivision(Long divisionId) {
        if (divisionId == null) return null;
        return divisionRepository.findById(divisionId).orElse(null);
    }

    private EventPackage resolvePlayerPackage(Long packageId, Long eventId) {
        if (packageId == null) return null;
        EventPackage pkg = packageRepository.findById(packageId)
                .orElseThrow(() -> new IllegalArgumentException("Package not found"));
        RegistrationEventGuards.validatePackageScope(
                pkg, RegistrationEventGuards.SCOPE_PLAYER, eventId);
        return pkg;
    }

    private void notifyPlayerSafe(PlayerEventRegistration reg) {
        try {
            User user = reg.getUser();
            if (user == null || user.getEmail() == null) return;
            String firstName = user.getFirstName() != null ? user.getFirstName() : user.getEmail();
            String eventName = reg.getEvent() != null ? reg.getEvent().getName() : "the event";
            boolean hasTeam = Boolean.TRUE.equals(reg.getHasTeam());
            emailService.sendPlayerRegistrationNotice(user.getEmail(), firstName, eventName, hasTeam);
        } catch (Exception e) {
            log.error("Failed to send player registration notice for reg {}: {}",
                    reg.getId(), e.getMessage());
            // Record in audit trail so admins can see registrations whose notification
            // emails were silently lost (fixes issue #227 — EMAIL_FAILED observability).
            try {
                Long userId = reg.getUser() != null ? reg.getUser().getId() : null;
                auditService.logAction(
                        "PLAYER_EVENT_REGISTRATIONS",
                        reg.getId(),
                        "EMAIL_FAILED",
                        userId,
                        Map.of("status", String.valueOf(reg.getStatus()),
                               "error", String.valueOf(e.getMessage())),
                        "Registration status updated to " + reg.getStatus()
                                + " but notification email could not be delivered: "
                                + e.getMessage());
            } catch (Exception auditEx) {
                log.error("Failed to write EMAIL_FAILED audit entry for reg {}: {}",
                        reg.getId(), auditEx.getMessage());
            }
        }
    }
}
