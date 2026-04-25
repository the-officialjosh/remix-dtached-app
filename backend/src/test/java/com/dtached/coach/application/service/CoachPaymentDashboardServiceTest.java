package com.dtached.coach.application.service;

import com.dtached.auth.domain.entity.User;
import com.dtached.auth.domain.exception.UserNotFoundException;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.payment.api.response.CoachPaymentDashboardResponse;
import com.dtached.payment.domain.entity.Payment;
import com.dtached.payment.infrastructure.repository.PaymentRepository;
import com.dtached.player.domain.entity.Player;
import com.dtached.registration.domain.entity.EventRegistration;
import com.dtached.registration.infrastructure.repository.EventRegistrationRepository;
import com.dtached.shared.domain.enums.TeamStaffRole;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.team.infrastructure.repository.TeamStaffRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link CoachPaymentDashboardService} — verifies the dashboard
 * aggregates payments across every team the caller has staff membership on,
 * folds in PLAYER_CARD_BY_COACH purchases, de-duplicates cross-category matches,
 * resolves event names via the registration join, and computes totals that
 * match the status buckets the UI renders. Issue #825.
 */
@ExtendWith(MockitoExtension.class)
class CoachPaymentDashboardServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private TeamStaffRepository teamStaffRepository;
    @Mock private PaymentRepository paymentRepository;
    @Mock private EventRegistrationRepository eventRegistrationRepository;
    @InjectMocks private CoachPaymentDashboardService service;

    private static final String EMAIL = "coach@test.com";
    private static final Long COACH_USER_ID = 42L;
    private static final Long TEAM_A_ID = 100L;
    private static final Long TEAM_B_ID = 200L;

    private User coach() {
        return User.builder().id(COACH_USER_ID).email(EMAIL).build();
    }

    private Team team(Long id, String name) {
        return Team.builder().id(id).name(name).build();
    }

    private TeamStaff staff(Team team) {
        return TeamStaff.builder().id(team.getId() + 500)
                .team(team)
                .role(TeamStaffRole.HEAD_COACH)
                .build();
    }

    private Player player(Long id, String first, String last) {
        return Player.builder().id(id).firstName(first).lastName(last).build();
    }

    private Payment payment(Long id, String type, String status, int amount,
                             Team team, Player player, Long registrationId, User user) {
        Payment p = Payment.builder()
                .user(user)
                .team(team)
                .player(player)
                .amountCents(amount)
                .currency("CAD")
                .status(status)
                .paymentType(type)
                .eventRegistrationId(registrationId)
                .build();
        p.setId(id);
        p.setCreatedAt(LocalDateTime.now().minusDays(id)); // deterministic ordering
        if ("COMPLETED".equals(status)) {
            p.setCompletedAt(LocalDateTime.now());
        }
        if ("REFUNDED".equals(status)) {
            p.setCompletedAt(LocalDateTime.now().minusHours(2));
            p.setRefundedAt(LocalDateTime.now());
            p.setRefundReason("Event cancelled");
        }
        return p;
    }

    private EventRegistration registration(Long id, String eventName) {
        TournamentEvent evt = new TournamentEvent();
        evt.setName(eventName);
        EventRegistration r = EventRegistration.builder().event(evt).build();
        r.setId(id);
        return r;
    }

    @Test
    void buildForEmail_aggregatesPaymentsAcrossAllManagedTeams() {
        User coach = coach();
        Team teamA = team(TEAM_A_ID, "Blue Dragons");
        Team teamB = team(TEAM_B_ID, "Red Falcons");

        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(coach));
        when(teamStaffRepository.findByUserId(COACH_USER_ID))
                .thenReturn(List.of(staff(teamA), staff(teamB)));

        Player alice = player(1L, "Alice", "Smith");
        Player bob = player(2L, "Bob", "Jones");

        Payment teamAEntry = payment(10L, "TEAM_ENTRY", "COMPLETED", 50000,
                teamA, null, 900L, coach);
        Payment teamBEntry = payment(11L, "TEAM_ENTRY", "PENDING", 50000,
                teamB, null, 901L, coach);
        Payment teamBRefund = payment(12L, "TEAM_ENTRY", "REFUNDED", 25000,
                teamB, null, 902L, coach);
        Payment coachCard = payment(13L, "PLAYER_CARD_BY_COACH", "COMPLETED", 999,
                teamA, alice, null, coach);

        when(paymentRepository.findByTeamId(TEAM_A_ID)).thenReturn(List.of(teamAEntry));
        when(paymentRepository.findByTeamId(TEAM_B_ID)).thenReturn(List.of(teamBEntry, teamBRefund));
        when(paymentRepository.findByUserId(COACH_USER_ID)).thenReturn(List.of(coachCard));
        when(eventRegistrationRepository.findAllByIdWithEventTeamPackage(any()))
                .thenReturn(List.of(
                        registration(900L, "Spring Cup"),
                        registration(901L, "Summer Slam"),
                        registration(902L, "Fall Classic")));

        // silence unused Bob — shows up only in totals
        lenient().when(paymentRepository.findById(anyLong())).thenReturn(Optional.empty());

        CoachPaymentDashboardResponse response = service.buildForEmail(EMAIL);

        assertEquals(4, response.payments().size(),
                "Should surface all four payments (two teams + coach-paid card)");

        Set<Long> ids = response.payments().stream()
                .map(CoachPaymentDashboardResponse.Entry::id)
                .collect(java.util.stream.Collectors.toSet());
        assertEquals(Set.of(10L, 11L, 12L, 13L), ids);

        CoachPaymentDashboardResponse.Totals totals = response.totals();
        assertEquals(4, totals.totalCount());
        assertEquals(2, totals.completedCount());
        assertEquals(50999, totals.totalRevenueCents(),
                "Revenue should sum only COMPLETED payments (50000 + 999)");
        assertEquals(1, totals.pendingCount());
        assertEquals(1, totals.refundedCount());
    }

    @Test
    void buildForEmail_deduplicatesPaymentAppearingInTeamAndUserQuery() {
        User coach = coach();
        Team teamA = team(TEAM_A_ID, "Blue Dragons");

        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(coach));
        when(teamStaffRepository.findByUserId(COACH_USER_ID))
                .thenReturn(List.of(staff(teamA)));

        // PLAYER_CARD_BY_COACH payment with user_id=coach AND team_id=teamA.
        // Without de-dup it would appear twice in the dashboard.
        Payment duplicate = payment(50L, "PLAYER_CARD_BY_COACH", "COMPLETED", 999,
                teamA, player(1L, "Alice", "Smith"), null, coach);

        when(paymentRepository.findByTeamId(TEAM_A_ID)).thenReturn(List.of(duplicate));
        when(paymentRepository.findByUserId(COACH_USER_ID)).thenReturn(List.of(duplicate));

        CoachPaymentDashboardResponse response = service.buildForEmail(EMAIL);

        assertEquals(1, response.payments().size(), "Payment seen via both queries must be de-duped");
        assertEquals(50L, response.payments().get(0).id());
        assertEquals(1, response.totals().totalCount());
    }

    @Test
    void buildForEmail_ignoresTeamEntryPaymentsFromUserQuery() {
        // findByUserId returns all payments initiated by the user. Only
        // PLAYER_CARD_BY_COACH should come through that second path — a
        // TEAM_ENTRY payment on a team this coach is NOT staff on must
        // NOT leak into the dashboard just because they happened to be
        // the user on the row.
        User coach = coach();

        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(coach));
        when(teamStaffRepository.findByUserId(COACH_USER_ID)).thenReturn(List.of());

        Team foreignTeam = team(999L, "Other Team");
        Payment strayTeamEntry = payment(60L, "TEAM_ENTRY", "COMPLETED", 50000,
                foreignTeam, null, null, coach);

        when(paymentRepository.findByUserId(COACH_USER_ID)).thenReturn(List.of(strayTeamEntry));

        CoachPaymentDashboardResponse response = service.buildForEmail(EMAIL);

        assertTrue(response.payments().isEmpty(),
                "TEAM_ENTRY must only surface via team-staff membership, never via user_id alone");
        assertEquals(0, response.totals().totalCount());
    }

    @Test
    void buildForEmail_resolvesEventNameForPaymentsWithRegistrationId() {
        User coach = coach();
        Team teamA = team(TEAM_A_ID, "Blue Dragons");

        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(coach));
        when(teamStaffRepository.findByUserId(COACH_USER_ID))
                .thenReturn(List.of(staff(teamA)));

        Payment entry = payment(70L, "TEAM_ENTRY", "COMPLETED", 50000, teamA, null, 800L, coach);
        when(paymentRepository.findByTeamId(TEAM_A_ID)).thenReturn(List.of(entry));
        when(paymentRepository.findByUserId(COACH_USER_ID)).thenReturn(List.of());
        when(eventRegistrationRepository.findAllByIdWithEventTeamPackage(List.of(800L)))
                .thenReturn(List.of(registration(800L, "Championship 2026")));

        CoachPaymentDashboardResponse response = service.buildForEmail(EMAIL);

        assertEquals("Championship 2026", response.payments().get(0).eventName());
        assertEquals("Blue Dragons", response.payments().get(0).teamName());
    }

    @Test
    void buildForEmail_skipsRegistrationLookupWhenNoPaymentHasRegistrationId() {
        User coach = coach();
        Team teamA = team(TEAM_A_ID, "Blue Dragons");

        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(coach));
        when(teamStaffRepository.findByUserId(COACH_USER_ID))
                .thenReturn(List.of(staff(teamA)));

        Payment card = payment(80L, "PLAYER_CARD_BY_COACH", "COMPLETED", 999,
                teamA, player(1L, "Alice", "Smith"), null, coach);
        when(paymentRepository.findByTeamId(TEAM_A_ID)).thenReturn(List.of(card));
        when(paymentRepository.findByUserId(COACH_USER_ID)).thenReturn(List.of(card));

        CoachPaymentDashboardResponse response = service.buildForEmail(EMAIL);

        assertEquals(1, response.payments().size());
        assertNull(response.payments().get(0).eventName());
        verify(eventRegistrationRepository, org.mockito.Mockito.never())
                .findAllByIdWithEventTeamPackage(any());
    }

    @Test
    void buildForEmail_throwsWhenUserNotFound() {
        when(userRepository.findByEmail("ghost@test.com")).thenReturn(Optional.empty());
        assertThrows(UserNotFoundException.class,
                () -> service.buildForEmail("ghost@test.com"));
    }

    @Test
    void buildForEmail_returnsEmptyDashboardWhenCoachHasNoTeamsAndNoCoachPaidCards() {
        User coach = coach();

        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(coach));
        when(teamStaffRepository.findByUserId(COACH_USER_ID)).thenReturn(List.of());
        when(paymentRepository.findByUserId(COACH_USER_ID)).thenReturn(List.of());

        CoachPaymentDashboardResponse response = service.buildForEmail(EMAIL);

        assertTrue(response.payments().isEmpty());
        assertEquals(0, response.totals().totalCount());
        assertEquals(0, response.totals().totalRevenueCents());
    }
}
