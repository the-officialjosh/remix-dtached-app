package com.dtached.registration.application.service;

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

    // --- Legacy / production-vocabulary statuses ---
    // These tests defend against the regression where the new machine recognised only
    // PENDING/ACCEPTED/REJECTED/CANCELLED while production frontend sends "APPROVED"
    // and PaymentFulfillmentService writes "CONFIRMED".

    @Test
    void pendingCanMoveToApproved_legacyAliasOfAccepted() {
        // Frontend admin "Accept" button (RegistrationSection.tsx) sends "APPROVED"
        assertDoesNotThrow(() -> RegistrationStatusMachine.requireLegalTransition("PENDING", "APPROVED"));
    }

    @Test
    void approvedIsKnownState_idempotent() {
        // Existing DB rows have status="APPROVED" — must be a recognised current state
        assertDoesNotThrow(() -> RegistrationStatusMachine.requireLegalTransition("APPROVED", "APPROVED"));
    }

    @Test
    void approvedCanMoveToCancelled() {
        // Admin can withdraw an approved registration
        assertDoesNotThrow(() -> RegistrationStatusMachine.requireLegalTransition("APPROVED", "CANCELLED"));
    }

    @Test
    void approvedCannotRevertToRejected() {
        // Once approved, cannot be rejected — admin must cancel instead
        assertThrows(IllegalStateException.class,
                () -> RegistrationStatusMachine.requireLegalTransition("APPROVED", "REJECTED"));
    }

    @Test
    void confirmedIsKnownState_idempotent() {
        // PaymentFulfillmentService writes status="CONFIRMED" on payment success;
        // RegistrationService.cancel() / transition() must operate on CONFIRMED registrations
        assertDoesNotThrow(() -> RegistrationStatusMachine.requireLegalTransition("CONFIRMED", "CONFIRMED"));
    }

    @Test
    void confirmedCanMoveToCancelled() {
        // Refund flow: a CONFIRMED registration can be cancelled (refund issued separately)
        assertDoesNotThrow(() -> RegistrationStatusMachine.requireLegalTransition("CONFIRMED", "CANCELLED"));
    }

    @Test
    void confirmedCannotRevertToAccepted() {
        // CONFIRMED is post-payment — going back to ACCEPTED would imply un-confirming;
        // the refund flow uses CONFIRMED → CANCELLED instead
        assertThrows(IllegalStateException.class,
                () -> RegistrationStatusMachine.requireLegalTransition("CONFIRMED", "ACCEPTED"));
    }
}
