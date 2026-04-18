package com.dtached.registration.application.service;

import com.dtached.event.domain.entity.EventDivision;
import com.dtached.event.domain.entity.EventPackage;
import com.dtached.registration.domain.entity.EventRegistration;
import com.dtached.registration.domain.entity.EventRegistrationPlayer;
import com.dtached.player.domain.entity.Player;
import com.dtached.registration.domain.entity.PlayerEventRegistration;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.auth.domain.entity.User;
import com.dtached.event.domain.entity.*;
import com.dtached.shared.domain.enums.UserRole;
import com.dtached.registration.domain.entity.EventRegistration;
import com.dtached.registration.domain.entity.EventRegistrationPlayer;
import com.dtached.registration.domain.entity.PlayerEventRegistration;
import com.dtached.registration.domain.value.RegistrationIntent;
import com.dtached.registration.domain.value.RegistrationView;
import com.dtached.registration.port.RegistrationEventContext;
import com.dtached.registration.port.RegistrationEventContextPort;
import com.dtached.registration.infrastructure.repository.PlayerEventRegistrationRepository;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.audit.application.service.AuditService;
import com.dtached.notification.application.service.EmailService;
import com.dtached.team.application.service.TeamAuthorizationHelper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import com.dtached.auth.domain.entity.User;
import com.dtached.player.domain.entity.Player;

/**
 * Individual-side of {@link RegistrationService}. Owns the
 * {@link PlayerEventRegistrationRepository} ({@code player_event_registrations} table).
 *
 * <p>Event-domain reads (Event, EventDivision, EventPackage) are routed through
 * {@link RegistrationEventContextPort} so this class never holds direct references
 * to Event-side repositories.
 *
 * <p>Package-private: callers should go through {@link RegistrationService}, not here.
 */
@Component
@RequiredArgsConstructor
@Slf4j
class IndividualRegistrationHandler {

    private final RegistrationEventContextPort eventContextPort;
    private final PlayerEventRegistrationRepository playerRegRepository;
    private final PlayerRepository playerRepository;
    private final TeamAuthorizationHelper authHelper;
    private final EmailService emailService;
    private final AuditService auditService;

    // ========== register ==========

    RegistrationView.IndividualView register(RegistrationIntent.IndividualIntent intent,
                                             String actorEmail) {
        RegistrationEventContext ctx = eventContextPort.loadForRegistration(
                intent.eventId(), intent.divisionId(), intent.packageId());

        TournamentEvent event = ctx.event();

        // Package scope validation — must happen after the port resolves the package.
        if (ctx.selectedPackage() != null) {
            RegistrationEventGuards.validatePackageScope(
                    ctx.selectedPackage(), RegistrationEventGuards.SCOPE_PLAYER, event.getId());
        }

        // Individuals are not capacity-gated — pass 0 so the maxTeams check only trips for
        // the published/deadline conditions.
        RegistrationEventGuards.validateOpenForRegistration(event, 0);

        User user = authHelper.requireUser(actorEmail);

        playerRegRepository.findByEventIdAndUserId(event.getId(), user.getId()).ifPresent(r -> {
            throw new IllegalStateException("You are already registered for this event");
        });

        Player profile = playerRepository.findFirstByUserId(user.getId()).orElse(null);

        PlayerEventRegistration reg = PlayerEventRegistration.builder()
                .event(event)
                .player(profile)
                .user(user)
                .division(ctx.division())
                .eventPackage(ctx.selectedPackage())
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

        if (intent.divisionId() != null || intent.packageId() != null) {
            RegistrationEventContext ctx = eventContextPort.loadForRegistration(
                    reg.getEvent().getId(), intent.divisionId(), intent.packageId());

            if (intent.divisionId() != null) {
                reg.setDivision(ctx.division());
            }
            if (intent.packageId() != null) {
                RegistrationEventGuards.validatePackageScope(
                        ctx.selectedPackage(), RegistrationEventGuards.SCOPE_PLAYER, ctx.event().getId());
                reg.setEventPackage(ctx.selectedPackage());
            }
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
                auditService.logAction(
                        "PLAYER_EVENT_REGISTRATIONS",
                        reg.getId(),
                        "EMAIL_FAILED",
                        null,   // system-triggered failure — player did not initiate the send
                        Map.<String, Object>of("status", String.valueOf(reg.getStatus()),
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
