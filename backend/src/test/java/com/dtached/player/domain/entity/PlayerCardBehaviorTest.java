package com.dtached.player.domain.entity;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Pure Java unit tests for {@link PlayerCard#activate()} and
 * {@link PlayerCard#confirmPayment()}.
 *
 * <p>No Spring context, no Mockito. Cards are built via the Lombok builder and
 * assertions are made directly on field values.
 *
 * @see com.dtached.team.application.service.PlayerMembershipService#approvePlayerMembership  — calls activate()
 * @see com.dtached.team.application.service.PlayerMembershipService#activateAfterPayment      — calls confirmPayment()
 */
class PlayerCardBehaviorTest {

    // ─── activate() ─────────────────────────────────────────────────────────

    @Test
    @DisplayName("activate() sets status to ACTIVE from PENDING")
    void activate_setsStatusActive() {
        PlayerCard card = PlayerCard.builder()
                .id(1L)
                .cardNumber("PC-000001")
                .status("PENDING")
                .paymentStatus("PENDING")
                .build();

        card.activate();

        assertThat(card.getStatus()).isEqualTo("ACTIVE");
    }

    @Test
    @DisplayName("activate() throws when card is already ACTIVE")
    void activate_throwsWhenAlreadyActive() {
        PlayerCard card = PlayerCard.builder()
                .id(1L)
                .cardNumber("PC-000001")
                .status("ACTIVE")
                .paymentStatus("PENDING")
                .build();

        assertThatThrownBy(card::activate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("already active");
    }

    @Test
    @DisplayName("activate() does not mutate paymentStatus when it throws (no partial mutation)")
    void activate_noPartialMutationOnThrow() {
        PlayerCard card = PlayerCard.builder()
                .id(1L)
                .cardNumber("PC-000001")
                .status("ACTIVE")
                .paymentStatus("PENDING")
                .build();

        assertThatThrownBy(card::activate)
                .isInstanceOf(IllegalStateException.class);

        // State is unchanged — the throw happened before any mutation
        assertThat(card.getStatus()).isEqualTo("ACTIVE");
        assertThat(card.getPaymentStatus()).isEqualTo("PENDING");
    }

    // ─── confirmPayment() ────────────────────────────────────────────────────

    @Test
    @DisplayName("confirmPayment() sets paymentStatus to PAID")
    void confirmPayment_setsPaymentStatusPaid() {
        PlayerCard card = PlayerCard.builder()
                .id(2L)
                .cardNumber("PC-000002")
                .status("ACTIVE")
                .paymentStatus("PENDING")
                .build();

        card.confirmPayment();

        assertThat(card.getPaymentStatus()).isEqualTo("PAID");
    }

    @Test
    @DisplayName("confirmPayment() throws when payment already confirmed")
    void confirmPayment_throwsWhenAlreadyPaid() {
        PlayerCard card = PlayerCard.builder()
                .id(2L)
                .cardNumber("PC-000002")
                .status("ACTIVE")
                .paymentStatus("PAID")
                .build();

        assertThatThrownBy(card::confirmPayment)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("already confirmed");
    }

    @Test
    @DisplayName("confirmPayment() does not mutate status when it throws (no partial mutation)")
    void confirmPayment_noPartialMutationOnThrow() {
        PlayerCard card = PlayerCard.builder()
                .id(2L)
                .cardNumber("PC-000002")
                .status("ACTIVE")
                .paymentStatus("PAID")
                .build();

        assertThatThrownBy(card::confirmPayment)
                .isInstanceOf(IllegalStateException.class);

        // State is unchanged
        assertThat(card.getPaymentStatus()).isEqualTo("PAID");
        assertThat(card.getStatus()).isEqualTo("ACTIVE");
    }
}
