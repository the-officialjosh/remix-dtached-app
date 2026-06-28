package com.dtached.team.application.service;

import com.dtached.player.domain.entity.Player;
import com.dtached.player.domain.entity.PlayerCard;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamDivision;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.auth.domain.entity.User;
import com.dtached.player.infrastructure.repository.PlayerCardRepository;
import com.dtached.player.infrastructure.repository.PlayerDivisionAssignmentRepository;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.team.infrastructure.repository.TeamDivisionRepository;
import com.dtached.player.domain.event.PlayerCardIssued;
import com.dtached.team.domain.event.PlayerJoinedTeam;
import com.dtached.team.domain.event.TeamMembershipRevoked;
import com.dtached.shared.domain.enums.AccountType;
import com.dtached.shared.domain.enums.DivisionAssignmentStatus;
import com.dtached.shared.domain.enums.TeamStaffRole;
import com.dtached.shared.domain.enums.UserRole;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import com.dtached.auth.application.service.UserService;
import com.dtached.auth.domain.entity.User;
import com.dtached.team.application.service.PlayerMembershipService;
import com.dtached.team.application.service.TeamAuthorizationHelper;
import com.dtached.team.application.service.TeamService;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamDivision;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.team.infrastructure.repository.TeamDivisionRepository;
import com.dtached.audit.application.service.AuditService;
import com.dtached.player.domain.entity.Player;
import com.dtached.player.domain.entity.PlayerCard;
import com.dtached.player.infrastructure.repository.PlayerCardRepository;
import com.dtached.player.infrastructure.repository.PlayerDivisionAssignmentRepository;
import com.dtached.player.infrastructure.repository.PlayerRepository;

/**
 * Unit tests for PlayerMembershipService — the player-side split of
 * the former MembershipService (#529).
 */
@ExtendWith(MockitoExtension.class)
class PlayerMembershipServiceTest {

    @Mock private PlayerRepository playerRepository;
    @Mock private PlayerCardRepository playerCardRepository;
    @Mock private PlayerDivisionAssignmentRepository playerDivisionAssignmentRepository;
    @Mock private TeamDivisionRepository teamDivisionRepository;
    @Mock private UserService userService;
    @Mock private TeamService teamService;
    @Mock private TeamAuthorizationHelper authHelper;
    @Mock private AuditService auditService;
    @Mock private ApplicationEventPublisher events;

    @InjectMocks private PlayerMembershipService service;

    private User buildUser(Long id, String email) {
        return User.builder()
                .id(id).email(email)
                .firstName("Ada").lastName("Lovelace")
                .accountType(AccountType.PLAYER)
                .role(UserRole.PLAYER)
                .build();
    }

    private Team buildTeam(Long id) {
        return Team.builder().id(id).name("Tigers").teamTag("TIG").status("APPROVED").rosterLocked(false).build();
    }

    // ─── getPlayerTeams() ──────────────────────────────────────

    @Test
    void getPlayerTeams_dropsTeamlessStubAndReturnsActiveOnly() {
        User user = buildUser(5L, "p@test.com");
        Team team = buildTeam(1L);
        Player stub = Player.builder().id(10L).user(user).team(null)
                .membershipStatus(null).status("FREE_AGENT").build();
        Player active = Player.builder().id(11L).user(user).team(team)
                .membershipStatus("ACTIVE").status("ON_TEAM").build();

        when(userService.findByEmail("p@test.com")).thenReturn(user);
        when(playerRepository.findByUserIdWithTeam(5L)).thenReturn(List.of(stub, active));
        when(playerCardRepository.findByPlayerIdIn(List.of(11L))).thenReturn(List.of());
        when(playerDivisionAssignmentRepository.findByPlayerIdInAndStatus(List.of(11L), DivisionAssignmentStatus.ACTIVE))
                .thenReturn(List.of());

        var teams = service.getPlayerTeams("p@test.com");

        assertEquals(1, teams.size());
        assertEquals(1L, teams.get(0).get("teamId"));
        assertEquals("ACTIVE", teams.get(0).get("membershipStatus"));
    }

    @Test
    void getPlayerTeams_dropsRejectedRows() {
        User user = buildUser(5L, "p@test.com");
        Team team = buildTeam(1L);
        Team team2 = buildTeam(2L);
        Player rejected = Player.builder().id(10L).user(user).team(team)
                .membershipStatus("REJECTED").build();
        Player active = Player.builder().id(11L).user(user).team(team2)
                .membershipStatus("ACTIVE").build();

        when(userService.findByEmail("p@test.com")).thenReturn(user);
        when(playerRepository.findByUserIdWithTeam(5L)).thenReturn(List.of(rejected, active));
        when(playerCardRepository.findByPlayerIdIn(List.of(11L))).thenReturn(List.of());
        when(playerDivisionAssignmentRepository.findByPlayerIdInAndStatus(List.of(11L), DivisionAssignmentStatus.ACTIVE))
                .thenReturn(List.of());

        var teams = service.getPlayerTeams("p@test.com");

        assertEquals(1, teams.size());
        assertEquals(2L, teams.get(0).get("teamId"));
    }

    @Test
    void getPlayerTeams_returnsEmptyWhenUserHasNoRows() {
        User user = buildUser(5L, "p@test.com");
        when(userService.findByEmail("p@test.com")).thenReturn(user);
        when(playerRepository.findByUserIdWithTeam(5L)).thenReturn(List.of());

        assertTrue(service.getPlayerTeams("p@test.com").isEmpty());
    }

    @Test
    void getPlayerTeams_batchLoadsCardsAndDivisions_noNPlusOne() {
        User user = buildUser(5L, "p@test.com");
        Team t1 = buildTeam(1L);
        Team t2 = buildTeam(2L);
        Player p1 = Player.builder().id(11L).user(user).team(t1).membershipStatus("ACTIVE").status("ON_TEAM").build();
        Player p2 = Player.builder().id(12L).user(user).team(t2).membershipStatus("ACTIVE").status("ON_TEAM").build();
        PlayerCard c1 = PlayerCard.builder().id(101L).player(p1).paymentStatus("PAID").build();

        when(userService.findByEmail("p@test.com")).thenReturn(user);
        when(playerRepository.findByUserIdWithTeam(5L)).thenReturn(List.of(p1, p2));
        when(playerCardRepository.findByPlayerIdIn(List.of(11L, 12L))).thenReturn(List.of(c1));
        when(playerDivisionAssignmentRepository.findByPlayerIdInAndStatus(List.of(11L, 12L), DivisionAssignmentStatus.ACTIVE))
                .thenReturn(List.of());

        var teams = service.getPlayerTeams("p@test.com");

        assertEquals(2, teams.size());
        assertEquals(true, teams.get(0).get("hasCard"));
        assertEquals("PAID", teams.get(0).get("cardPaymentStatus"));
        assertEquals(false, teams.get(1).get("hasCard"));
        // The point of the fix: cards + divisions are each loaded in ONE batch call,
        // never once-per-team (the old 3N+1).
        verify(playerCardRepository, times(1)).findByPlayerIdIn(any());
        verify(playerCardRepository, never()).findByPlayerId(any());
        verify(playerDivisionAssignmentRepository, times(1)).findByPlayerIdInAndStatus(any(), any());
    }

    // ─── joinTeamAsPlayer() ────────────────────────────────────

    @Test
    void joinTeamAsPlayer_createsNewMembershipAndCard_andPublishesEvents() {
        User user = buildUser(5L, "p@test.com");
        Team team = buildTeam(1L);
        TeamDivision div = TeamDivision.builder().id(7L).team(team).name("Elite").build();

        when(userService.findById(5L)).thenReturn(user);
        when(teamService.findById(1L)).thenReturn(team);
        when(playerRepository.findFirstByUserId(5L)).thenReturn(Optional.empty());
        when(playerRepository.save(any(Player.class))).thenAnswer(i -> {
            Player p = i.getArgument(0); p.setId(99L); return p;
        });
        when(playerCardRepository.save(any(PlayerCard.class))).thenAnswer(i -> {
            PlayerCard c = i.getArgument(0); c.setId(500L); return c;
        });
        when(teamDivisionRepository.findById(7L)).thenReturn(Optional.of(div));
        when(playerDivisionAssignmentRepository.existsByPlayerIdAndDivisionId(99L, 7L)).thenReturn(false);

        Player result = service.joinTeamAsPlayer(5L, 1L, List.of(7L));

        assertNotNull(result);
        assertEquals("PENDING_APPROVAL", result.getMembershipStatus());
        verify(playerCardRepository).save(any(PlayerCard.class));
        verify(events).publishEvent(any(PlayerJoinedTeam.class));
        verify(events).publishEvent(any(PlayerCardIssued.class));
    }

    @Test
    void joinTeamAsPlayer_reusesMembership_whenAlreadyOnTeam() {
        User user = buildUser(5L, "p@test.com");
        Team team = buildTeam(1L);
        Player existing = Player.builder().id(99L).user(user).team(team).membershipStatus("ACTIVE").build();

        when(userService.findById(5L)).thenReturn(user);
        when(teamService.findById(1L)).thenReturn(team);
        when(playerRepository.findFirstByUserId(5L)).thenReturn(Optional.of(existing));

        Player result = service.joinTeamAsPlayer(5L, 1L, List.of());

        assertSame(existing, result);
        verify(playerRepository, never()).save(any());
        verify(playerCardRepository, never()).save(any());
        verify(events, never()).publishEvent(any(PlayerJoinedTeam.class));
    }

    @Test
    void joinTeamAsPlayer_reusesTeamlessPlayer_insteadOfCreatingNewRow() {
        // #985: a user who registered (team-less Player) then joins a team must
        // reuse that Player, not spawn a duplicate row carrying the team.
        User user = buildUser(5L, "p@test.com");
        Team team = buildTeam(1L);
        Player existing = Player.builder().id(99L).user(user).team(null)
                .firstName("Ada").lastName("Lovelace").status("FREE_AGENT").build();

        when(userService.findById(5L)).thenReturn(user);
        when(teamService.findById(1L)).thenReturn(team);
        when(playerRepository.findFirstByUserId(5L)).thenReturn(Optional.of(existing));
        when(playerRepository.save(any(Player.class))).thenAnswer(i -> i.getArgument(0));
        when(playerCardRepository.save(any(PlayerCard.class))).thenAnswer(i -> {
            PlayerCard c = i.getArgument(0); c.setId(501L); return c;
        });

        Player result = service.joinTeamAsPlayer(5L, 1L, List.of());

        // Same row, now carrying the team; no new Player created.
        assertSame(existing, result);
        assertEquals(1L, result.getTeam().getId());
        assertEquals("PENDING_APPROVAL", result.getMembershipStatus());
        ArgumentCaptor<Player> saved = ArgumentCaptor.forClass(Player.class);
        verify(playerRepository).save(saved.capture());
        assertEquals(99L, saved.getValue().getId());
        // Card was missing, so it is created + issued exactly once.
        verify(playerCardRepository).save(any(PlayerCard.class));
        verify(events).publishEvent(any(PlayerJoinedTeam.class));
        verify(events).publishEvent(any(PlayerCardIssued.class));
    }

    @Test
    void joinTeamAsPlayer_rejectsJoiningSecondTeam_whenAlreadyOnAnotherTeam() {
        User user = buildUser(5L, "p@test.com");
        Team current = buildTeam(2L);
        Team target = buildTeam(1L);
        Player existing = Player.builder().id(99L).user(user).team(current)
                .membershipStatus("APPROVED_PENDING_PAYMENT").build();

        when(userService.findById(5L)).thenReturn(user);
        when(teamService.findById(1L)).thenReturn(target);
        when(playerRepository.findFirstByUserId(5L)).thenReturn(Optional.of(existing));

        assertThrows(IllegalStateException.class,
                () -> service.joinTeamAsPlayer(5L, 1L, List.of()));
        verify(playerRepository, never()).save(any());
    }

    @Test
    void joinTeamAsPlayer_rejectsCoachAccountType() {
        User user = buildUser(5L, "c@test.com");
        user.setAccountType(AccountType.COACH);
        Team team = buildTeam(1L);
        when(userService.findById(5L)).thenReturn(user);
        when(teamService.findById(1L)).thenReturn(team);

        assertThrows(IllegalStateException.class,
                () -> service.joinTeamAsPlayer(5L, 1L, List.of()));
    }

    // ─── approvePlayerMembership() ────────────────────────────

    @Test
    void approvePlayerMembership_flipsStatusAndActivatesCard() {
        User approver = buildUser(1L, "hc@test.com");
        Team team = buildTeam(10L);
        Player player = Player.builder().id(50L).team(team).user(buildUser(5L, "p@test.com"))
                .membershipStatus("PENDING_APPROVAL").build();
        TeamStaff approverStaff = TeamStaff.builder().id(11L).user(approver).team(team)
                .role(TeamStaffRole.HEAD_COACH).status("ACTIVE").build();
        PlayerCard card = PlayerCard.builder().id(500L).player(player).status("PENDING").cardNumber("PC-000050").build();

        when(userService.findById(1L)).thenReturn(approver);
        when(playerRepository.findById(50L)).thenReturn(Optional.of(player));
        // authHelper.requireManagerRole does nothing (HEAD_COACH is in allowed set)
        when(playerDivisionAssignmentRepository.findByPlayerId(50L)).thenReturn(List.of());
        when(playerCardRepository.findByPlayerId(50L)).thenReturn(Optional.of(card));

        service.approvePlayerMembership(50L, 1L);

        assertEquals("APPROVED_PENDING_PAYMENT", player.getMembershipStatus());
        assertEquals("ON_TEAM", player.getStatus());
        assertEquals("ACTIVE", card.getStatus());
        verify(auditService).logAction(eq("PLAYERS"), eq(50L), eq("MEMBERSHIP_APPROVED"), any(), any(), any());
        verify(events).publishEvent(any(PlayerCardIssued.class));
    }

    @Test
    void approvePlayerMembership_throwsIfNotPending() {
        User approver = buildUser(1L, "hc@test.com");
        Team team = buildTeam(10L);
        Player player = Player.builder().id(50L).team(team).membershipStatus("ACTIVE").build();

        when(userService.findById(1L)).thenReturn(approver);
        when(playerRepository.findById(50L)).thenReturn(Optional.of(player));

        assertThrows(IllegalStateException.class, () -> service.approvePlayerMembership(50L, 1L));
    }

    @Test
    void approvePlayerMembership_rejectsNonManagerCoach() {
        User approver = buildUser(1L, "asst@test.com");
        Team team = buildTeam(10L);
        Player player = Player.builder().id(50L).team(team).membershipStatus("PENDING_APPROVAL").build();

        when(userService.findById(1L)).thenReturn(approver);
        when(playerRepository.findById(50L)).thenReturn(Optional.of(player));
        doThrow(new AccessDeniedException("Only head coaches or team managers can approve team memberships"))
                .when(authHelper).requireManagerRole(eq(approver), eq(10L), any(Set.class), any(String.class));

        assertThrows(AccessDeniedException.class, () -> service.approvePlayerMembership(50L, 1L));
    }

    // ─── rejectPlayerMembership() ──────────────────────────────

    @Test
    void rejectPlayerMembership_setsRejectedAndPublishesEvent() {
        User actor = buildUser(1L, "hc@test.com");
        Team team = buildTeam(10L);
        Player player = Player.builder().id(50L).team(team).user(buildUser(5L, "p@test.com"))
                .membershipStatus("PENDING_APPROVAL").build();
        TeamStaff hc = TeamStaff.builder().id(11L).user(actor).team(team)
                .role(TeamStaffRole.HEAD_COACH).status("ACTIVE").build();

        when(userService.findById(1L)).thenReturn(actor);
        when(playerRepository.findById(50L)).thenReturn(Optional.of(player));
        // authHelper.requireManagerRole does nothing (HEAD_COACH is in allowed set)
        when(playerDivisionAssignmentRepository.findByPlayerId(50L)).thenReturn(List.of());

        service.rejectPlayerMembership(50L, 1L);

        assertEquals("REJECTED", player.getMembershipStatus());
        verify(events).publishEvent(any(TeamMembershipRevoked.class));
    }

    // ─── activateAfterPayment() ────────────────────────────────

    @Test
    void activateAfterPayment_setsActiveAndFlipsCardPaid() {
        Player player = Player.builder().id(50L).user(buildUser(5L, "p@test.com"))
                .membershipStatus("APPROVED_PENDING_PAYMENT").build();
        PlayerCard card = PlayerCard.builder().id(500L).player(player).cardNumber("PC-000050")
                .status("ACTIVE").paymentStatus("PENDING").build();

        when(playerRepository.findById(50L)).thenReturn(Optional.of(player));
        when(playerCardRepository.findByPlayerId(50L)).thenReturn(Optional.of(card));

        service.activateAfterPayment(50L);

        assertEquals("ACTIVE", player.getMembershipStatus());
        assertEquals("PAID", card.getPaymentStatus());
        ArgumentCaptor<PlayerCardIssued> captor = ArgumentCaptor.forClass(PlayerCardIssued.class);
        verify(events).publishEvent(captor.capture());
        assertEquals("PAID", captor.getValue().status());
    }

    @Test
    void activateAfterPayment_throwsIfNotInApprovedPendingPayment() {
        Player player = Player.builder().id(50L).membershipStatus("ACTIVE").build();
        when(playerRepository.findById(50L)).thenReturn(Optional.of(player));

        assertThrows(IllegalStateException.class, () -> service.activateAfterPayment(50L));
    }
}
