package com.dtached.admin.application.service;

import com.dtached.admin.api.response.ReconciliationResponse;
import com.dtached.auth.domain.entity.User;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.payment.domain.entity.Payment;
import com.dtached.payment.infrastructure.repository.PaymentRepository;
import com.dtached.player.domain.entity.Player;
import com.dtached.registration.domain.entity.EventRegistration;
import com.dtached.registration.infrastructure.repository.EventRegistrationRepository;
import com.dtached.team.domain.entity.Team;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminReconciliationServiceTest {

    @Mock private PaymentRepository paymentRepository;
    @Mock private EventRegistrationRepository eventRegistrationRepository;

    @InjectMocks private AdminReconciliationService service;

    private LocalDateTime from;
    private LocalDateTime to;

    @BeforeEach
    void setUp() {
        from = LocalDateTime.of(2026, 1, 1, 0, 0);
        to = LocalDateTime.of(2026, 12, 31, 23, 59);
    }

    @Test
    void reconcile_tagsCompletedPaymentWithNoStripeRefAsUnprocessedEvent() {
        Payment p = clean(payment(1L, "COMPLETED", "TEAM_ENTRY", null, null, 12L));
        when(paymentRepository.findByCreatedAtBetween(from, to)).thenReturn(List.of(p));
        when(eventRegistrationRepository.findAllByIdWithEventTeamPackage(List.of(12L)))
                .thenReturn(List.of(registration(12L, "Spring Cup", "Blue Dragons")));

        ReconciliationResponse out = service.reconcile(from, to, null);

        assertThat(out.rows()).hasSize(1);
        assertThat(out.rows().get(0).discrepancyType()).isEqualTo("UNPROCESSED_EVENT");
        assertThat(out.summary().totalPayments()).isEqualTo(1);
        assertThat(out.summary().withoutStripeRef()).isEqualTo(1);
        assertThat(out.summary().discrepancyCount()).isEqualTo(1);
        assertThat(out.summary().discrepanciesByType()).containsEntry("UNPROCESSED_EVENT", 1);
    }

    @Test
    void reconcile_tagsStripeReferencedRegistrationPaymentWithNoRegAsOrphanedCharge() {
        Payment p = clean(payment(2L, "COMPLETED", "TEAM_ENTRY", "cs_orphan", "pi_orphan", null));
        when(paymentRepository.findByCreatedAtBetween(from, to)).thenReturn(List.of(p));

        ReconciliationResponse out = service.reconcile(from, to, null);

        assertThat(out.rows().get(0).discrepancyType()).isEqualTo("ORPHANED_CHARGE");
        assertThat(out.summary().withStripeRef()).isEqualTo(1);
        assertThat(out.summary().discrepanciesByType()).containsEntry("ORPHANED_CHARGE", 1);
    }

    @Test
    void reconcile_leavesCleanPaymentUntagged() {
        Payment p = clean(payment(3L, "COMPLETED", "TEAM_ENTRY", "cs_ok", "pi_ok", 13L));
        when(paymentRepository.findByCreatedAtBetween(from, to)).thenReturn(List.of(p));
        when(eventRegistrationRepository.findAllByIdWithEventTeamPackage(List.of(13L)))
                .thenReturn(List.of(registration(13L, "Summer Slam", "Red Hawks")));

        ReconciliationResponse out = service.reconcile(from, to, null);

        assertThat(out.rows().get(0).discrepancyType()).isNull();
        assertThat(out.rows().get(0).eventName()).isEqualTo("Summer Slam");
        assertThat(out.summary().discrepancyCount()).isZero();
    }

    @Test
    void reconcile_doesNotFlagNonRegistrationPaymentTypeAsOrphanedCharge() {
        // A player-card purchase with a Stripe ref but no eventRegistrationId
        // is NOT an orphaned charge — those payments legitimately lack a registration.
        Payment p = clean(payment(4L, "COMPLETED", "PLAYER_CARD", "cs_card", "pi_card", null));
        when(paymentRepository.findByCreatedAtBetween(from, to)).thenReturn(List.of(p));

        ReconciliationResponse out = service.reconcile(from, to, null);

        assertThat(out.rows().get(0).discrepancyType()).isNull();
    }

    @Test
    void reconcile_filtersByStatusWhenProvided() {
        Payment ok = clean(payment(5L, "COMPLETED", "TEAM_ENTRY", "cs_a", null, 15L));
        Payment pending = clean(payment(6L, "PENDING", "TEAM_ENTRY", null, null, 16L));
        when(paymentRepository.findByCreatedAtBetween(from, to)).thenReturn(List.of(ok, pending));
        when(eventRegistrationRepository.findAllByIdWithEventTeamPackage(List.of(15L)))
                .thenReturn(List.of(registration(15L, "Fall Classic", "Gold")));

        ReconciliationResponse out = service.reconcile(from, to, "COMPLETED");

        assertThat(out.rows()).hasSize(1);
        assertThat(out.rows().get(0).paymentId()).isEqualTo(5L);
    }

    @Test
    void reconcile_hydratesEventAndTeamFromRegistrationBatch() {
        Payment a = clean(payment(7L, "COMPLETED", "TEAM_ENTRY", "cs_a", null, 21L));
        Payment b = clean(payment(8L, "COMPLETED", "TEAM_ENTRY", "cs_b", null, 22L));
        when(paymentRepository.findByCreatedAtBetween(from, to)).thenReturn(List.of(a, b));
        when(eventRegistrationRepository.findAllByIdWithEventTeamPackage(anyList()))
                .thenReturn(List.of(
                        registration(21L, "Cup A", "Team A"),
                        registration(22L, "Cup B", "Team B")
                ));

        ReconciliationResponse out = service.reconcile(from, to, null);

        assertThat(out.rows()).extracting(ReconciliationResponse.Row::eventName)
                .containsExactlyInAnyOrder("Cup A", "Cup B");
    }

    @Test
    void reconcile_producesEmptySummaryWhenWindowIsEmpty() {
        when(paymentRepository.findByCreatedAtBetween(from, to)).thenReturn(List.of());

        ReconciliationResponse out = service.reconcile(from, to, null);

        assertThat(out.rows()).isEmpty();
        assertThat(out.summary().totalPayments()).isZero();
        assertThat(out.summary().discrepanciesByType()).isEmpty();
    }

    @Test
    void reconcileCsv_includesHeaderAndOneRowPerPayment() {
        Payment p = clean(payment(9L, "COMPLETED", "TEAM_ENTRY", "cs_x", null, 30L));
        when(paymentRepository.findByCreatedAtBetween(from, to)).thenReturn(List.of(p));
        when(eventRegistrationRepository.findAllByIdWithEventTeamPackage(List.of(30L)))
                .thenReturn(List.of(registration(30L, "Invitational", "Neutrals")));

        String csv = service.reconcileCsv(from, to, null);

        assertThat(csv.lines().count()).isEqualTo(2);
        assertThat(csv).startsWith("paymentId,stripeSessionId,");
        assertThat(csv).contains("Invitational").contains("Neutrals");
    }

    // ───── Fixture helpers ─────────────────────────────────────────

    private Payment payment(Long id, String status, String type, String session, String intent, Long regId) {
        Payment p = new Payment();
        p.setId(id);
        p.setStatus(status);
        p.setPaymentType(type);
        p.setStripeSessionId(session);
        p.setStripePaymentIntentId(intent);
        p.setEventRegistrationId(regId);
        p.setAmountCents(50000);
        p.setCurrency("CAD");
        return p;
    }

    private Payment clean(Payment p) {
        User u = new User();
        u.setEmail("test@example.com");
        p.setUser(u);
        Player pl = new Player();
        pl.setFirstName("Jane");
        pl.setLastName("Doe");
        p.setPlayer(pl);
        return p;
    }

    private EventRegistration registration(Long id, String eventName, String teamName) {
        EventRegistration r = new EventRegistration();
        r.setId(id);
        TournamentEvent e = new TournamentEvent();
        e.setName(eventName);
        r.setEvent(e);
        Team t = new Team();
        t.setName(teamName);
        r.setTeam(t);
        return r;
    }
}
