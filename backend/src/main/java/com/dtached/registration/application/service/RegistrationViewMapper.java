package com.dtached.registration.application.service;

import com.dtached.registration.domain.entity.EventRegistration;
import com.dtached.registration.domain.entity.EventRegistrationPlayer;
import com.dtached.registration.domain.entity.PlayerEventRegistration;
import com.dtached.registration.domain.value.RegistrationView;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Pure functions from persisted entities to {@link RegistrationView} records.
 *
 * <p>Kept separate from the JPA-backed {@code EventMapper} (which uses MapStruct + knows
 * about DTO shapes) so the handlers depend on this file alone — no MapStruct baggage,
 * no cross-package leak of entity-to-DTO concerns.
 */
final class RegistrationViewMapper {

    private RegistrationViewMapper() {}

    static RegistrationView.TeamView toTeamView(EventRegistration reg) {
        List<Long> playerIds = reg.getRegistrationPlayers() == null
                ? List.of()
                : reg.getRegistrationPlayers().stream()
                    .map(p -> p.getPlayer().getId())
                    .collect(Collectors.toList());

        return new RegistrationView.TeamView(
                reg.getId(),
                reg.getEvent().getId(),
                reg.getEvent().getName(),
                reg.getStatus(),
                reg.getPaymentStatus(),
                reg.getRegisteredAt() != null ? reg.getRegisteredAt().toString() : null,
                reg.getTeam() != null ? reg.getTeam().getId() : null,
                reg.getTeam() != null ? reg.getTeam().getName() : null,
                reg.getDivision() != null ? reg.getDivision().getId() : null,
                reg.getDivision() != null ? reg.getDivision().getName() : null,
                reg.getSelectedPackage() != null ? reg.getSelectedPackage().getId() : null,
                reg.getSelectedPackage() != null ? reg.getSelectedPackage().getName() : null,
                reg.getRosterLocked(),
                reg.getPurchasedSlots(),
                reg.getPaidSlots(),
                reg.getSelectedPackage() != null ? reg.getSelectedPackage().getPrice() : null,
                playerIds
        );
    }

    static RegistrationView.IndividualView toIndividualView(PlayerEventRegistration reg) {
        String userName = null;
        if (reg.getUser() != null) {
            String first = reg.getUser().getFirstName();
            String last = reg.getUser().getLastName();
            if (first != null || last != null) {
                userName = (first == null ? "" : first)
                        + (first != null && last != null ? " " : "")
                        + (last == null ? "" : last);
            }
        }

        return new RegistrationView.IndividualView(
                reg.getId(),
                reg.getEvent().getId(),
                reg.getEvent().getName(),
                reg.getStatus(),
                reg.getPaymentStatus(),
                reg.getRegisteredAt() != null ? reg.getRegisteredAt().toString() : null,
                reg.getUser() != null ? reg.getUser().getId() : null,
                userName,
                reg.getDivision() != null ? reg.getDivision().getId() : null,
                reg.getDivision() != null ? reg.getDivision().getName() : null,
                reg.getEventPackage() != null ? reg.getEventPackage().getId() : null,
                reg.getEventPackage() != null ? reg.getEventPackage().getName() : null,
                reg.getJerseySize(),
                reg.getShortsSize(),
                reg.getTeamName(),
                reg.getCategory(),
                reg.getHasTeam(),
                reg.getVideoUrl(),
                reg.getNotes()
        );
    }

    /**
     * Map a roster slot (player-assigned-to-team-registration) to its read-only view.
     * The id exposed is the parent team registration id, not the join-table id —
     * this matches what the frontend has always shown and keeps handles consistent.
     */
    static RegistrationView.TeamAssignedView toTeamAssignedView(EventRegistrationPlayer slot) {
        EventRegistration teamReg = slot.getEventRegistration();
        String paymentStatus = Boolean.TRUE.equals(slot.getCardCoveragePurchased())
                ? "COVERED"
                : "TEAM_MANAGED";

        return new RegistrationView.TeamAssignedView(
                teamReg.getId(),
                teamReg.getEvent().getId(),
                teamReg.getEvent().getName(),
                teamReg.getStatus(),
                paymentStatus,
                teamReg.getRegisteredAt() != null ? teamReg.getRegisteredAt().toString() : null,
                teamReg.getTeam() != null ? teamReg.getTeam().getId() : null,
                teamReg.getTeam() != null ? teamReg.getTeam().getName() : null,
                teamReg.getDivision() != null ? teamReg.getDivision().getId() : null,
                teamReg.getDivision() != null ? teamReg.getDivision().getName() : null
        );
    }
}
