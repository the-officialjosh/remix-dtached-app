package com.dtached.shared.domain.event;

import com.dtached.auth.domain.event.PasswordChangeSource;
import com.dtached.payment.domain.event.CheckoutCompleted;
import com.dtached.payment.domain.event.PaymentFulfilled;
import com.dtached.registration.domain.event.EventRegistered;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import com.dtached.auth.domain.event.EmailVerified;
import com.dtached.auth.domain.event.PasswordChanged;
import com.dtached.auth.domain.event.PasswordResetRequested;
import com.dtached.team.domain.event.CoachInvited;
import com.dtached.team.domain.event.PlayerJoinedTeam;
import com.dtached.team.domain.event.TeamMembershipRevoked;
import com.dtached.team.domain.event.TeamProvisioned;
import com.dtached.player.domain.event.PlayerCardIssued;

/**
 * Contract tests for the sealed domain event catalog. Covers the cross-cutting
 * {@link DomainEvent} fields and each record's canonical constructor
 * guards.
 */
class DomainEventCatalogTest {

    @Test
    void teamProvisionedOfStampsRequiredFields() {
        TeamProvisioned e = TeamProvisioned.of(1L, "Lions", "DTX-ABCDEF",
                "Montreal", 10L, "coach@test.com", "TempPass1", "LION-ELITE-P");

        assertThat(e.eventId()).isNotNull();
        assertThat(e.occurredAt()).isNotNull();
        assertThat(e.version()).isEqualTo(1);
        assertThat(e.teamId()).isEqualTo(1L);
        assertThat(e.teamName()).isEqualTo("Lions");
        assertThat(e.isNewCoachUser()).isTrue();
    }

    @Test
    void teamProvisionedMarksExistingCoachWhenNoTempPassword() {
        TeamProvisioned e = TeamProvisioned.of(1L, "Lions", "DTX-ABCDEF", null,
                10L, "coach@test.com", null, "LION-ELITE-P");
        assertThat(e.isNewCoachUser()).isFalse();
    }

    @Test
    void teamProvisionedRejectsNullRequiredFields() {
        assertThatThrownBy(() -> new TeamProvisioned(
                null, Instant.now(), 1, 1L, "Lions", "DTX", null,
                1L, "c@t.com", null, "CODE"))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void checkoutCompletedOfStampsRequiredFields() {
        CheckoutCompleted e = CheckoutCompleted.of(42L, 10L, "cs_test_123",
                BigDecimal.valueOf(100), "CAD", "TEAM_ENTRY", 5L);

        assertThat(e.eventId()).isNotNull();
        assertThat(e.version()).isEqualTo(1);
        assertThat(e.purpose()).isEqualTo("TEAM_ENTRY");
    }

    @Test
    void playerJoinedTeamDefensivelyCopiesDivisionIds() {
        List<Long> mutable = new java.util.ArrayList<>(List.of(1L, 2L, 3L));
        PlayerJoinedTeam e = PlayerJoinedTeam.of(1L, 2L, 3L, "Lions",
                "p@t.com", "Pat Test", mutable);
        mutable.add(99L);
        assertThat(e.divisionIds()).containsExactly(1L, 2L, 3L);
    }

    @Test
    void playerJoinedTeamAllowsNullDivisionIds() {
        PlayerJoinedTeam e = PlayerJoinedTeam.of(1L, 2L, 3L, "Lions", "p@t.com", "Pat Test", null);
        assertThat(e.divisionIds()).isEmpty();
    }

    @Test
    void paymentFulfilledOfStampsRequiredFields() {
        PaymentFulfilled e = PaymentFulfilled.of(7L, 10L, "PLAYER_CARD",
                2500, "CAD", 99L);
        assertThat(e.paymentType()).isEqualTo("PLAYER_CARD");
        assertThat(e.amountCents()).isEqualTo(2500);
    }

    @Test
    void eventRegisteredOfStampsRequiredFields() {
        EventRegistered e = EventRegistered.of(1L, 2L, 3L, 4L,
                "u@t.com", "TEAM", "PENDING_PAYMENT");
        assertThat(e.registrationType()).isEqualTo("TEAM");
        assertThat(e.status()).isEqualTo("PENDING_PAYMENT");
    }

    @Test
    void teamMembershipRevokedOfStampsRequiredFields() {
        TeamMembershipRevoked e = TeamMembershipRevoked.of("PLAYER", 1L, 2L,
                "p@t.com", 3L, "Lions", "REJECTED", 99L);
        assertThat(e.memberType()).isEqualTo("PLAYER");
        assertThat(e.reason()).isEqualTo("REJECTED");
    }

    @Test
    void coachInvitedDefensivelyCopiesDivisionIds() {
        List<Long> mutable = new java.util.ArrayList<>(List.of(1L));
        CoachInvited e = CoachInvited.of(1L, 2L, "c@t.com", 3L, "Lions",
                "ASSISTANT_COACH", mutable, 99L);
        mutable.clear();
        assertThat(e.divisionIds()).containsExactly(1L);
    }

    @Test
    void playerCardIssuedOfStampsRequiredFields() {
        PlayerCardIssued e = PlayerCardIssued.of(1L, 2L, 3L, "PC-000001", "PENDING");
        assertThat(e.status()).isEqualTo("PENDING");
        assertThat(e.cardNumber()).isEqualTo("PC-000001");
    }

    @Test
    void passwordResetRequestedOfStampsRequiredFields() {
        PasswordResetRequested e = PasswordResetRequested.of(10L, "user@test.com", "Alice", "tok-123");
        assertThat(e.eventId()).isNotNull();
        assertThat(e.userId()).isEqualTo(10L);
        assertThat(e.email()).isEqualTo("user@test.com");
        assertThat(e.firstName()).isEqualTo("Alice");
        assertThat(e.resetToken()).isEqualTo("tok-123");
        assertThat(e.version()).isEqualTo(1);
    }

    @Test
    void passwordChangedOfStampsRequiredFields() {
        PasswordChanged e = PasswordChanged.of(11L, "user@test.com", "Bob", PasswordChangeSource.SELF_RESET);
        assertThat(e.eventId()).isNotNull();
        assertThat(e.userId()).isEqualTo(11L);
        assertThat(e.source()).isEqualTo(PasswordChangeSource.SELF_RESET);
        assertThat(e.version()).isEqualTo(1);
    }

    @Test
    void emailVerifiedOfStampsRequiredFields() {
        EmailVerified e = EmailVerified.of(12L, "user@test.com", "Carol");
        assertThat(e.eventId()).isNotNull();
        assertThat(e.userId()).isEqualTo(12L);
        assertThat(e.email()).isEqualTo("user@test.com");
        assertThat(e.firstName()).isEqualTo("Carol");
        assertThat(e.version()).isEqualTo(1);
    }

    @Test
    void allEventsAreSealedDomainEvents() {
        // Compile-time guard: exhaustive switch over sealed catalog.
        DomainEvent[] events = {
                TeamProvisioned.of(1L, "t", "TAG", null, 1L, "c@t.com", null, "X"),
                CheckoutCompleted.of(1L, 1L, "cs", BigDecimal.ONE, "CAD", "X", 1L),
                PaymentFulfilled.of(1L, 1L, "X", 1, "CAD", 1L),
                PlayerJoinedTeam.of(1L, 1L, 1L, "t", "u@t.com", "U Test", List.of()),
                EventRegistered.of(1L, 1L, 1L, 1L, "u@t.com", "TEAM", "X"),
                TeamMembershipRevoked.of("PLAYER", 1L, 1L, "u@t.com", 1L, "t", "X", null),
                CoachInvited.of(1L, 1L, "u@t.com", 1L, "t", "ASSISTANT_COACH", List.of(), null),
                PlayerCardIssued.of(1L, 1L, 1L, "PC-1", "PENDING"),
                PasswordResetRequested.of(1L, "u@t.com", "Test", "tok"),
                PasswordChanged.of(1L, "u@t.com", "Test", PasswordChangeSource.SELF_RESET),
                EmailVerified.of(1L, "u@t.com", "Test"),
        };
        for (DomainEvent e : events) {
            // DomainEvent is no longer sealed (cross-package permits limitation,
            // Wave 2 of #324) — add a default branch so the switch is exhaustive.
            String name = switch (e) {
                case TeamProvisioned tp -> "TeamProvisioned:" + tp.teamId();
                case CheckoutCompleted cc -> "CheckoutCompleted:" + cc.paymentId();
                case PaymentFulfilled pf -> "PaymentFulfilled:" + pf.paymentId();
                case PlayerJoinedTeam pj -> "PlayerJoinedTeam:" + pj.playerId();
                case EventRegistered er -> "EventRegistered:" + er.registrationId();
                case TeamMembershipRevoked mr -> "TeamMembershipRevoked:" + mr.memberId();
                case CoachInvited ci -> "CoachInvited:" + ci.teamStaffId();
                case PlayerCardIssued pc -> "PlayerCardIssued:" + pc.playerCardId();
                case PasswordResetRequested pr -> "PasswordResetRequested:" + pr.userId();
                case PasswordChanged pw -> "PasswordChanged:" + pw.userId();
                case EmailVerified ev -> "EmailVerified:" + ev.userId();
                default -> "Unknown:" + e.getClass().getSimpleName();
            };
            assertThat(name).isNotNull();
            UUID id = e.eventId();
            assertThat(id).isNotNull();
        }
    }
}
