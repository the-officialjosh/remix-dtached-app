package com.dtached.registration.domain.entity;

import com.dtached.registration.domain.entity.EventRegistration;
import com.dtached.registration.domain.entity.EventRegistrationPlayer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Pure Java unit tests for the bidirectional EventRegistration ↔ EventRegistrationPlayer
 * relationship helpers.
 *
 * <p>EventRegistration is the parent with {@code orphanRemoval = true}, so the
 * {@code registrationPlayers} collection must stay in sync with each child's
 * {@code eventRegistration} back-reference — otherwise orphan-removal fires
 * unpredictably (issue #243).
 */
class EventRegistrationRelationshipTest {

    @Test
    @DisplayName("addRegistrationPlayer syncs both sides")
    void addRegistrationPlayerSyncsBothSides() {
        EventRegistration registration = EventRegistration.builder().build();
        EventRegistrationPlayer entry = EventRegistrationPlayer.builder().build();

        registration.addRegistrationPlayer(entry);

        assertThat(entry.getEventRegistration()).isSameAs(registration);
        assertThat(registration.getRegistrationPlayers()).containsExactly(entry);
    }

    @Test
    @DisplayName("addRegistrationPlayer is idempotent")
    void addRegistrationPlayerIdempotent() {
        EventRegistration registration = EventRegistration.builder().build();
        EventRegistrationPlayer entry = EventRegistrationPlayer.builder().build();

        registration.addRegistrationPlayer(entry);
        registration.addRegistrationPlayer(entry);

        assertThat(registration.getRegistrationPlayers()).containsExactly(entry);
    }

    @Test
    @DisplayName("removeRegistrationPlayer detaches the child")
    void removeRegistrationPlayerDetaches() {
        EventRegistration registration = EventRegistration.builder().build();
        EventRegistrationPlayer entry = EventRegistrationPlayer.builder().build();
        registration.addRegistrationPlayer(entry);

        registration.removeRegistrationPlayer(entry);

        assertThat(registration.getRegistrationPlayers()).isEmpty();
        assertThat(entry.getEventRegistration()).isNull();
    }

    @Test
    @DisplayName("addRegistrationPlayer moves a child from a previous registration")
    void addRegistrationPlayerMovesFromPreviousRegistration() {
        EventRegistration registrationA = EventRegistration.builder().build();
        EventRegistration registrationB = EventRegistration.builder().build();
        EventRegistrationPlayer entry = EventRegistrationPlayer.builder().build();
        registrationA.addRegistrationPlayer(entry);

        registrationB.addRegistrationPlayer(entry);

        assertThat(entry.getEventRegistration()).isSameAs(registrationB);
        assertThat(registrationA.getRegistrationPlayers()).doesNotContain(entry);
        assertThat(registrationB.getRegistrationPlayers()).containsExactly(entry);
    }

    @Test
    @DisplayName("EventRegistrationPlayer.assignToRegistration syncs both sides")
    void childAssignToRegistrationSyncsBothSides() {
        EventRegistration registration = EventRegistration.builder().build();
        EventRegistrationPlayer entry = EventRegistrationPlayer.builder().build();

        entry.assignToRegistration(registration);

        assertThat(entry.getEventRegistration()).isSameAs(registration);
        assertThat(registration.getRegistrationPlayers()).containsExactly(entry);
    }

    @Test
    @DisplayName("EventRegistrationPlayer.assignToRegistration moves from old parent")
    void childAssignReassignmentMoves() {
        EventRegistration registrationA = EventRegistration.builder().build();
        EventRegistration registrationB = EventRegistration.builder().build();
        EventRegistrationPlayer entry = EventRegistrationPlayer.builder().build();
        entry.assignToRegistration(registrationA);

        entry.assignToRegistration(registrationB);

        assertThat(entry.getEventRegistration()).isSameAs(registrationB);
        assertThat(registrationA.getRegistrationPlayers()).doesNotContain(entry);
        assertThat(registrationB.getRegistrationPlayers()).containsExactly(entry);
    }

    @Test
    @DisplayName("EventRegistrationPlayer.removeFromRegistration clears both sides")
    void childRemoveFromRegistrationClears() {
        EventRegistration registration = EventRegistration.builder().build();
        EventRegistrationPlayer entry = EventRegistrationPlayer.builder().build();
        entry.assignToRegistration(registration);

        entry.removeFromRegistration();

        assertThat(entry.getEventRegistration()).isNull();
        assertThat(registration.getRegistrationPlayers()).isEmpty();
    }

    @Test
    @DisplayName("assignToRegistration(null) behaves like removeFromRegistration")
    void childAssignNullRemoves() {
        EventRegistration registration = EventRegistration.builder().build();
        EventRegistrationPlayer entry = EventRegistrationPlayer.builder().build();
        entry.assignToRegistration(registration);

        entry.assignToRegistration(null);

        assertThat(entry.getEventRegistration()).isNull();
        assertThat(registration.getRegistrationPlayers()).isEmpty();
    }
}
