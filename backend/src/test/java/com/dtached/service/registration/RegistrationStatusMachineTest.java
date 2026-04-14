package com.dtached.service.registration;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RegistrationStatusMachineTest {

    @Test
    void pendingCanMoveToAccepted() {
        assertDoesNotThrow(() -> RegistrationStatusMachine.requireLegalTransition("PENDING", "ACCEPTED"));
    }

    @Test
    void pendingCanMoveToRejected() {
        assertDoesNotThrow(() -> RegistrationStatusMachine.requireLegalTransition("PENDING", "REJECTED"));
    }

    @Test
    void pendingCanMoveToCancelled() {
        assertDoesNotThrow(() -> RegistrationStatusMachine.requireLegalTransition("PENDING", "CANCELLED"));
    }

    @Test
    void acceptedCanMoveToCancelled() {
        assertDoesNotThrow(() -> RegistrationStatusMachine.requireLegalTransition("ACCEPTED", "CANCELLED"));
    }

    @Test
    void rejectedIsTerminal() {
        assertThrows(IllegalStateException.class,
                () -> RegistrationStatusMachine.requireLegalTransition("REJECTED", "ACCEPTED"));
    }

    @Test
    void cancelledIsTerminal() {
        assertThrows(IllegalStateException.class,
                () -> RegistrationStatusMachine.requireLegalTransition("CANCELLED", "ACCEPTED"));
    }

    @Test
    void sameStatusIsIdempotentNoop() {
        // same->same is allowed (idempotent admin action)
        assertDoesNotThrow(() -> RegistrationStatusMachine.requireLegalTransition("PENDING", "PENDING"));
        assertDoesNotThrow(() -> RegistrationStatusMachine.requireLegalTransition("ACCEPTED", "ACCEPTED"));
    }

    @Test
    void unknownTargetRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> RegistrationStatusMachine.requireLegalTransition("PENDING", "NOPE"));
    }

    @Test
    void unknownCurrentRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> RegistrationStatusMachine.requireLegalTransition("WEIRD", "ACCEPTED"));
    }

    @Test
    void nullsRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> RegistrationStatusMachine.requireLegalTransition(null, "ACCEPTED"));
        assertThrows(IllegalArgumentException.class,
                () -> RegistrationStatusMachine.requireLegalTransition("PENDING", null));
    }
}
