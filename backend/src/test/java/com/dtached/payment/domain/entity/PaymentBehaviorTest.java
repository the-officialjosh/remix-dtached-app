package com.dtached.payment.domain.entity;

import com.dtached.payment.domain.entity.Payment;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Pure Java unit tests for {@link Payment#markPaid()} and
 * {@link Payment#refund(String)}.
 *
 * <p>Verifies each behavior method encapsulates its full state transition
 * (status flip plus the companion timestamp / reason columns) and guards
 * against redundant transitions without partial mutation.
 *
 * <p>These tests are intentionally free of Spring context, Mockito, and
 * Hibernate — a {@code Payment} is built via the Lombok {@code @SuperBuilder}
 * and assertions check field values directly.
 *
 * @see com.dtached.payment.application.service.PaymentService#refundPayment — full-refund path
 * @see com.dtached.payment.application.checkout.CheckoutOrchestrator#settle — markPaid path
 */
class PaymentBehaviorTest {

    // ─── markPaid() ──────────────────────────────────────────────────────

    @Test
    @DisplayName("markPaid() flips status to COMPLETED and stamps completedAt")
    void markPaid_happyPath_shouldSetStatusAndTimestamp() {
        Payment payment = Payment.builder()
                .id(1L)
                .amountCents(2500)
                .currency("CAD")
                .status("PENDING")
                .paymentType("PLAYER_CARD_SELF")
                .build();
        assertThat(payment.getCompletedAt()).isNull();

        LocalDateTime before = LocalDateTime.now();
        payment.markPaid();
        LocalDateTime after = LocalDateTime.now();

        assertThat(payment.getStatus()).isEqualTo("COMPLETED");
        assertThat(payment.getCompletedAt())
                .isNotNull()
                .isBetween(before, after);
    }

    @Test
    @DisplayName("markPaid() throws IllegalStateException when already COMPLETED")
    void markPaid_alreadyPaid_shouldThrow() {
        Payment payment = Payment.builder()
                .id(1L)
                .amountCents(2500)
                .currency("CAD")
                .status("COMPLETED")
                .paymentType("PLAYER_CARD_SELF")
                .build();

        assertThatThrownBy(payment::markPaid)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("COMPLETED");
    }

    @Test
    @DisplayName("markPaid() throws IllegalStateException when already REFUNDED")
    void markPaid_alreadyRefunded_shouldThrow() {
        Payment payment = Payment.builder()
                .id(1L)
                .amountCents(2500)
                .currency("CAD")
                .status("REFUNDED")
                .paymentType("PLAYER_CARD_SELF")
                .build();

        assertThatThrownBy(payment::markPaid)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("REFUNDED");
    }

    @Test
    @DisplayName("markPaid() leaves state unchanged when it throws (no partial mutation)")
    void markPaid_noPartialMutation_onThrow() {
        LocalDateTime originalCompletedAt = LocalDateTime.now().minusDays(3);
        Payment payment = Payment.builder()
                .id(1L)
                .amountCents(2500)
                .currency("CAD")
                .status("COMPLETED")
                .completedAt(originalCompletedAt)
                .paymentType("PLAYER_CARD_SELF")
                .build();

        assertThatThrownBy(payment::markPaid)
                .isInstanceOf(IllegalStateException.class);

        assertThat(payment.getStatus()).isEqualTo("COMPLETED");
        assertThat(payment.getCompletedAt()).isEqualTo(originalCompletedAt);
    }

    // ─── refund(reason) ──────────────────────────────────────────────────

    @Test
    @DisplayName("refund(reason) flips status, stamps refundedAt, and stores reason")
    void refund_happyPath_shouldSetStatusTimestampReason() {
        Payment payment = Payment.builder()
                .id(1L)
                .amountCents(2500)
                .currency("CAD")
                .status("COMPLETED")
                .completedAt(LocalDateTime.now().minusHours(1))
                .paymentType("PLAYER_CARD_SELF")
                .build();
        assertThat(payment.getRefundedAt()).isNull();
        assertThat(payment.getRefundReason()).isNull();

        LocalDateTime before = LocalDateTime.now();
        payment.refund("Duplicate charge reported by player");
        LocalDateTime after = LocalDateTime.now();

        assertThat(payment.getStatus()).isEqualTo("REFUNDED");
        assertThat(payment.getRefundedAt())
                .isNotNull()
                .isBetween(before, after);
        assertThat(payment.getRefundReason()).isEqualTo("Duplicate charge reported by player");
    }

    @Test
    @DisplayName("refund() throws IllegalStateException when payment is still PENDING")
    void refund_notYetPaid_shouldThrow() {
        Payment payment = Payment.builder()
                .id(1L)
                .amountCents(2500)
                .currency("CAD")
                .status("PENDING")
                .paymentType("PLAYER_CARD_SELF")
                .build();

        assertThatThrownBy(() -> payment.refund("any reason"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("PENDING");
    }

    @Test
    @DisplayName("refund() throws IllegalStateException when payment is already REFUNDED")
    void refund_alreadyRefunded_shouldThrow() {
        Payment payment = Payment.builder()
                .id(1L)
                .amountCents(2500)
                .currency("CAD")
                .status("REFUNDED")
                .paymentType("PLAYER_CARD_SELF")
                .build();

        assertThatThrownBy(() -> payment.refund("second thoughts"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("REFUNDED");
    }

    @Test
    @DisplayName("refund(null) throws IllegalArgumentException")
    void refund_nullReason_shouldThrow() {
        Payment payment = Payment.builder()
                .id(1L)
                .amountCents(2500)
                .currency("CAD")
                .status("COMPLETED")
                .paymentType("PLAYER_CARD_SELF")
                .build();

        assertThatThrownBy(() -> payment.refund(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Refund reason");
    }

    @Test
    @DisplayName("refund(\"   \") throws IllegalArgumentException for blank reason")
    void refund_blankReason_shouldThrow() {
        Payment payment = Payment.builder()
                .id(1L)
                .amountCents(2500)
                .currency("CAD")
                .status("COMPLETED")
                .paymentType("PLAYER_CARD_SELF")
                .build();

        assertThatThrownBy(() -> payment.refund("   "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Refund reason");
    }

    @Test
    @DisplayName("refund() leaves state unchanged when it throws (no partial mutation)")
    void refund_noPartialMutation_onThrow() {
        LocalDateTime completedAt = LocalDateTime.now().minusHours(2);
        // PENDING row: reason validation passes (non-blank), but the
        // state guard throws. Documents that the status check fires
        // before any field is touched.
        Payment payment = Payment.builder()
                .id(1L)
                .amountCents(2500)
                .currency("CAD")
                .status("PENDING")
                .completedAt(completedAt)
                .paymentType("PLAYER_CARD_SELF")
                .build();

        assertThatThrownBy(() -> payment.refund("attempted refund"))
                .isInstanceOf(IllegalStateException.class);

        // State is unchanged — neither refundedAt nor refundReason was set
        assertThat(payment.getStatus()).isEqualTo("PENDING");
        assertThat(payment.getCompletedAt()).isEqualTo(completedAt);
        assertThat(payment.getRefundedAt()).isNull();
        assertThat(payment.getRefundReason()).isNull();
    }
}
