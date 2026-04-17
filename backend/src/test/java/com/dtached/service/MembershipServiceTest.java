package com.dtached.service;

import com.dtached.events.CoachInvited;
import com.dtached.events.PlayerCardIssued;
import com.dtached.events.PlayerJoinedTeam;
import com.dtached.events.TeamMembershipRevoked;
import com.dtached.model.*;
import com.dtached.model.enums.*;
import com.dtached.repository.*;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MembershipServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private UserService userService;
    @Mock private PlayerRepository playerRepository;
    @Mock private PlayerCardRepository playerCardRepository;
    @Mock private PlayerDivisionAssignmentRepository playerDivisionAssignmentRepository;
    @Mock private TeamStaffRepository teamStaffRepository;
    @Mock private CoachDivisionScopeRepository coachDivisionScopeRepository;
    @Mock private TeamDivisionRepository teamDivisionRepository;
    @Mock private TeamRepository teamRepository;
    @Mock private AuditService auditService;
    @Mock private ApplicationEventPublisher events;
    @InjectMocks private MembershipService service;

    // ─── setAccountType ───

    @Test
    void setAccountType_shouldSetOnce() {
        User user = User.builder().id(1L).accountType(null).build();
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        service.setAccountType(1L, AccountType.PLAYER);

        assertEquals(AccountType.PLAYER, user.getAccountType());
        verify(userRepository).save(user);
    }

    @Test
    void setAccountType_shouldRejectIfAlreadySet() {
        User user = User.builder().id(1L).accountType(AccountType.COACH).build();
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        assertThrows(IllegalStateException.class, () -> service.setAccountType(1L, AccountType.PLAYER));
    }

    // ─── joinTeamAsPlayer ───

    @Test
    void joinTeamAsPlayer_shouldCreateNewMembership() {
        User user = User.builder().id(1L).email("p@t.com").firstName("John").lastName("Doe").accountType(AccountType.PLAYER).build();
        Team team = Team.builder().id(10L).name("Lions").build();
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(teamRepository.findById(10L)).thenReturn(Optional.of(team));
        when(playerRepository.findByUserIdAndTeamId(1L, 10L)).thenReturn(Optional.empty());
        when(playerRepository.save(any(Player.class))).thenAnswer(i -> {
            Player p = i.getArgument(0); p.setId(100L); return p;
        });
        when(playerCardRepository.save(any(PlayerCard.class))).thenAnswer(i -> {
            PlayerCard c = i.getArgument(0); c.setId(200L); return c;
        });

        Player result = service.joinTeamAsPlayer(1L, 10L, List.of());

        assertEquals("PENDING_APPROVAL", result.getMembershipStatus());
        assertEquals("FREE_AGENT", result.getStatus());
        verify(playerCardRepository).save(any(PlayerCard.class));

        // Orchestrator publishes PlayerJoinedTeam + PlayerCardIssued, not audit.
        ArgumentCaptor<Object> eventCaptor = ArgumentCaptor.forClass(Object.class);
        verify(events, times(2)).publishEvent(eventCaptor.capture());
        List<Object> published = eventCaptor.getAllValues();
        assertThat(published).hasAtLeastOneElementOfType(PlayerJoinedTeam.class);
        assertThat(published).hasAtLeastOneElementOfType(PlayerCardIssued.class);

        PlayerJoinedTeam pj = (PlayerJoinedTeam) published.stream()
                .filter(e -> e instanceof PlayerJoinedTeam).findFirst().orElseThrow();
        assertThat(pj.playerId()).isEqualTo(100L);
        assertThat(pj.userId()).isEqualTo(1L);
        assertThat(pj.teamId()).isEqualTo(10L);
        assertThat(pj.teamName()).isEqualTo("Lions");

        PlayerCardIssued pc = (PlayerCardIssued) published.stream()
                .filter(e -> e instanceof PlayerCardIssued).findFirst().orElseThrow();
        assertThat(pc.playerCardId()).isEqualTo(200L);
        assertThat(pc.status()).isEqualTo("PENDING");

        verifyNoInteractions(auditService);
    }

    // ─── joinTeamAsCoach ───

    @Test
    void joinTeamAsCoach_shouldCreatePendingStaffAndPublishCoachInvited() {
        User user = User.builder().id(2L).email("c@t.com").accountType(AccountType.COACH).build();
        Team team = Team.builder().id(10L).name("Lions").build();
        when(userRepository.findById(2L)).thenReturn(Optional.of(user));
        when(teamRepository.findById(10L)).thenReturn(Optional.of(team));
        when(teamStaffRepository.findByUserIdAndTeamId(2L, 10L)).thenReturn(Optional.empty());
        when(teamStaffRepository.save(any(TeamStaff.class))).thenAnswer(i -> {
            TeamStaff s = i.getArgument(0); s.setId(300L); return s;
        });

        service.joinTeamAsCoach(2L, 10L, TeamStaffRole.ASSISTANT_COACH, List.of());

        ArgumentCaptor<CoachInvited> captor = ArgumentCaptor.forClass(CoachInvited.class);
        verify(events).publishEvent(captor.capture());
        CoachInvited ci = captor.getValue();
        assertThat(ci.teamStaffId()).isEqualTo(300L);
        assertThat(ci.userId()).isEqualTo(2L);
        assertThat(ci.teamId()).isEqualTo(10L);
        assertThat(ci.role()).isEqualTo("ASSISTANT_COACH");
        assertThat(ci.invitedByUserId()).isNull();

        verifyNoInteractions(auditService);
    }

    // ─── rejectPlayerMembership ───

    @Test
    void rejectPlayerMembership_shouldMarkRejectedAndPublishRevokedEvent() {
        User rejecter = User.builder().id(99L).role(UserRole.ADMIN).build();
        User playerUser = User.builder().id(1L).email("p@t.com").build();
        Team team = Team.builder().id(7L).name("Lions").build();
        Player player = Player.builder().id(15L).user(playerUser).team(team).membershipStatus("PENDING_APPROVAL").build();

        when(userRepository.findById(99L)).thenReturn(Optional.of(rejecter));
        when(playerRepository.findById(15L)).thenReturn(Optional.of(player));
        when(playerDivisionAssignmentRepository.findByPlayerId(15L)).thenReturn(List.of());

        service.rejectPlayerMembership(15L, 99L);

        assertThat(player.getMembershipStatus()).isEqualTo("REJECTED");

        ArgumentCaptor<TeamMembershipRevoked> captor = ArgumentCaptor.forClass(TeamMembershipRevoked.class);
        verify(events).publishEvent(captor.capture());
        TeamMembershipRevoked mr = captor.getValue();
        assertThat(mr.memberType()).isEqualTo("PLAYER");
        assertThat(mr.memberId()).isEqualTo(15L);
        assertThat(mr.teamId()).isEqualTo(7L);
        assertThat(mr.reason()).isEqualTo("REJECTED");
        assertThat(mr.performedByUserId()).isEqualTo(99L);

        verifyNoInteractions(auditService);
    }

    @Test
    void joinTeamAsPlayer_shouldRejectCoachAccount() {
        User user = User.builder().id(1L).accountType(AccountType.COACH).build();
        Team team = Team.builder().id(10L).build();
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(teamRepository.findById(10L)).thenReturn(Optional.of(team));

        assertThrows(IllegalStateException.class, () -> service.joinTeamAsPlayer(1L, 10L, List.of()));
    }

    // ─── approvePlayerMembership ───

    @Test
    void approvePlayerMembership_shouldUpdateStatus() {
        User approver = User.builder().id(99L).role(UserRole.COACH).build();
        Team team = Team.builder().id(7L).build();
        Player player = Player.builder().id(1L).team(team).membershipStatus("PENDING_APPROVAL").build();
        TeamStaff staff = TeamStaff.builder().id(5L).team(team).user(approver).status("ACTIVE").role(TeamStaffRole.HEAD_COACH).build();

        when(userRepository.findById(99L)).thenReturn(Optional.of(approver));
        when(playerRepository.findById(1L)).thenReturn(Optional.of(player));
        when(teamStaffRepository.findByUserIdAndTeamId(99L, 7L)).thenReturn(Optional.of(staff));
        when(playerDivisionAssignmentRepository.findByPlayerId(1L)).thenReturn(List.of());
        when(playerCardRepository.findByPlayerId(1L)).thenReturn(Optional.empty());

        service.approvePlayerMembership(1L, 99L);

        assertEquals("APPROVED_PENDING_PAYMENT", player.getMembershipStatus());
        assertEquals("ON_TEAM", player.getStatus());
    }

    @Test
    void approvePlayerMembership_shouldPublishPlayerCardIssuedActive() {
        // RFC B1 follow-up (issue #350): flipping the card to ACTIVE must
        // publish PlayerCardIssued(status=ACTIVE) so the member receives
        // the "Your player card is active" notification.
        User approver = User.builder().id(99L).role(UserRole.COACH).build();
        User playerUser = User.builder().id(50L).email("p@t.com").build();
        Team team = Team.builder().id(7L).build();
        Player player = Player.builder().id(1L).user(playerUser).team(team)
                .membershipStatus("PENDING_APPROVAL").build();
        TeamStaff staff = TeamStaff.builder().id(5L).team(team).user(approver)
                .status("ACTIVE").role(TeamStaffRole.HEAD_COACH).build();
        PlayerCard card = PlayerCard.builder().id(200L).player(player)
                .cardNumber("PC-000001").status("PENDING").paymentStatus("PENDING").build();

        when(userRepository.findById(99L)).thenReturn(Optional.of(approver));
        when(playerRepository.findById(1L)).thenReturn(Optional.of(player));
        when(teamStaffRepository.findByUserIdAndTeamId(99L, 7L)).thenReturn(Optional.of(staff));
        when(playerDivisionAssignmentRepository.findByPlayerId(1L)).thenReturn(List.of());
        when(playerCardRepository.findByPlayerId(1L)).thenReturn(Optional.of(card));

        service.approvePlayerMembership(1L, 99L);

        ArgumentCaptor<PlayerCardIssued> captor = ArgumentCaptor.forClass(PlayerCardIssued.class);
        verify(events).publishEvent(captor.capture());
        PlayerCardIssued ev = captor.getValue();
        assertThat(ev.playerCardId()).isEqualTo(200L);
        assertThat(ev.playerId()).isEqualTo(1L);
        assertThat(ev.userId()).isEqualTo(50L);
        assertThat(ev.cardNumber()).isEqualTo("PC-000001");
        assertThat(ev.status()).isEqualTo("ACTIVE");
    }

    @Test
    void approvePlayerMembership_shouldNotPublishWhenNoCardExists() {
        // Legacy rows without a PlayerCard: nothing to transition, so no event.
        User approver = User.builder().id(99L).role(UserRole.COACH).build();
        User playerUser = User.builder().id(50L).email("p@t.com").build();
        Team team = Team.builder().id(7L).build();
        Player player = Player.builder().id(1L).user(playerUser).team(team)
                .membershipStatus("PENDING_APPROVAL").build();
        TeamStaff staff = TeamStaff.builder().id(5L).team(team).user(approver)
                .status("ACTIVE").role(TeamStaffRole.HEAD_COACH).build();

        when(userRepository.findById(99L)).thenReturn(Optional.of(approver));
        when(playerRepository.findById(1L)).thenReturn(Optional.of(player));
        when(teamStaffRepository.findByUserIdAndTeamId(99L, 7L)).thenReturn(Optional.of(staff));
        when(playerDivisionAssignmentRepository.findByPlayerId(1L)).thenReturn(List.of());
        when(playerCardRepository.findByPlayerId(1L)).thenReturn(Optional.empty());

        service.approvePlayerMembership(1L, 99L);

        verifyNoInteractions(events);
    }

    @Test
    void approvePlayerMembership_shouldRejectIfNotPending() {
        User approver = User.builder().id(99L).role(UserRole.ADMIN).build();
        Player player = Player.builder().id(1L).membershipStatus("ACTIVE").build();

        when(userRepository.findById(99L)).thenReturn(Optional.of(approver));
        when(playerRepository.findById(1L)).thenReturn(Optional.of(player));

        assertThrows(IllegalStateException.class, () -> service.approvePlayerMembership(1L, 99L));
    }

    @Test
    void approvePlayerMembership_shouldRejectUnauthorizedApprover() {
        User approver = User.builder().id(99L).role(UserRole.COACH).build();
        Team team = Team.builder().id(7L).build();
        Player player = Player.builder().id(1L).team(team).membershipStatus("PENDING_APPROVAL").build();
        TeamStaff staff = TeamStaff.builder().id(5L).team(team).user(approver).status("ACTIVE").role(TeamStaffRole.ASSISTANT_COACH).build();

        when(userRepository.findById(99L)).thenReturn(Optional.of(approver));
        when(playerRepository.findById(1L)).thenReturn(Optional.of(player));
        when(teamStaffRepository.findByUserIdAndTeamId(99L, 7L)).thenReturn(Optional.of(staff));

        assertThrows(AccessDeniedException.class, () -> service.approvePlayerMembership(1L, 99L));
    }

    // ─── activateAfterPayment ───

    @Test
    void activateAfterPayment_shouldActivate() {
        Player player = Player.builder().id(1L).membershipStatus("APPROVED_PENDING_PAYMENT").build();
        when(playerRepository.findById(1L)).thenReturn(Optional.of(player));
        when(playerCardRepository.findByPlayerId(1L)).thenReturn(Optional.empty());

        service.activateAfterPayment(1L);

        assertEquals("ACTIVE", player.getMembershipStatus());
    }

    @Test
    void activateAfterPayment_shouldPublishPlayerCardIssuedPaid() {
        // RFC B1 follow-up (issue #350): flipping the card's paymentStatus
        // to PAID must publish PlayerCardIssued(status=PAID) so the member
        // receives the "Player card purchase confirmed" notification.
        User playerUser = User.builder().id(50L).email("p@t.com").build();
        Player player = Player.builder().id(1L).user(playerUser)
                .membershipStatus("APPROVED_PENDING_PAYMENT").build();
        PlayerCard card = PlayerCard.builder().id(200L).player(player)
                .cardNumber("PC-000001").status("ACTIVE").paymentStatus("PENDING").build();
        when(playerRepository.findById(1L)).thenReturn(Optional.of(player));
        when(playerCardRepository.findByPlayerId(1L)).thenReturn(Optional.of(card));

        service.activateAfterPayment(1L);

        ArgumentCaptor<PlayerCardIssued> captor = ArgumentCaptor.forClass(PlayerCardIssued.class);
        verify(events).publishEvent(captor.capture());
        PlayerCardIssued ev = captor.getValue();
        assertThat(ev.playerCardId()).isEqualTo(200L);
        assertThat(ev.playerId()).isEqualTo(1L);
        assertThat(ev.userId()).isEqualTo(50L);
        assertThat(ev.cardNumber()).isEqualTo("PC-000001");
        assertThat(ev.status()).isEqualTo("PAID");
    }

    @Test
    void activateAfterPayment_shouldNotPublishWhenNoCardExists() {
        Player player = Player.builder().id(1L).membershipStatus("APPROVED_PENDING_PAYMENT").build();
        when(playerRepository.findById(1L)).thenReturn(Optional.of(player));
        when(playerCardRepository.findByPlayerId(1L)).thenReturn(Optional.empty());

        service.activateAfterPayment(1L);

        verifyNoInteractions(events);
    }

    @Test
    void activateAfterPayment_shouldRejectWrongState() {
        Player player = Player.builder().id(1L).membershipStatus("PENDING_APPROVAL").build();
        when(playerRepository.findById(1L)).thenReturn(Optional.of(player));

        assertThrows(IllegalStateException.class, () -> service.activateAfterPayment(1L));
    }

    // ─── createDivision ───

    @Test
    void createDivision_shouldSaveWithInviteCodes() {
        Team team = Team.builder().id(1L).name("Lions").teamTag("DTX-LIONS").build();
        when(teamRepository.findById(1L)).thenReturn(Optional.of(team));
        when(teamDivisionRepository.save(any(TeamDivision.class))).thenAnswer(i -> {
            TeamDivision d = i.getArgument(0); d.setId(1L); return d;
        });

        TeamDivision result = service.createDivision(1L, "U18", "U18 FR");

        assertEquals("U18", result.getName());
        assertEquals("ACTIVE", result.getStatus());
        verify(teamDivisionRepository).save(any(TeamDivision.class));
    }

    // ─── coachHasDivisionAccess ───

    @Test
    void coachHasDivisionAccess_shouldReturnTrueForHeadCoach() {
        TeamStaff staff = TeamStaff.builder().id(1L).role(TeamStaffRole.HEAD_COACH).build();
        when(teamStaffRepository.findById(1L)).thenReturn(Optional.of(staff));

        assertTrue(service.coachHasDivisionAccess(1L, 5L));
    }

    @Test
    void coachHasDivisionAccess_shouldCheckScopeForAssistant() {
        TeamStaff staff = TeamStaff.builder().id(1L).role(TeamStaffRole.ASSISTANT_COACH).build();
        when(teamStaffRepository.findById(1L)).thenReturn(Optional.of(staff));
        when(coachDivisionScopeRepository.existsByTeamStaffIdAndDivisionId(1L, 5L)).thenReturn(true);

        assertTrue(service.coachHasDivisionAccess(1L, 5L));
    }

    @Test
    void updateManagedDivisions_shouldRejectAssistantCoach() {
        User actor = User.builder().id(9L).role(UserRole.COACH).build();
        Team team = Team.builder().id(2L).build();
        TeamStaff actorStaff = TeamStaff.builder().id(9L).team(team).user(actor).status("ACTIVE").role(TeamStaffRole.ASSISTANT_COACH).build();
        TeamStaff targetStaff = TeamStaff.builder().id(5L).team(team).status("ACTIVE").role(TeamStaffRole.ASSISTANT_COACH).build();

        when(userRepository.findById(9L)).thenReturn(Optional.of(actor));
        when(teamStaffRepository.findById(5L)).thenReturn(Optional.of(targetStaff));
        when(teamStaffRepository.findByUserIdAndTeamId(9L, 2L)).thenReturn(Optional.of(actorStaff));

        assertThrows(AccessDeniedException.class, () -> service.updateManagedDivisions(9L, 5L, List.of(11L)));
    }

    @Test
    void reassignPlayerDivision_shouldRequireDivisionAccess() {
        User actor = User.builder().id(7L).role(UserRole.COACH).build();
        Team team = Team.builder().id(3L).build();
        TeamStaff staff = TeamStaff.builder().id(8L).team(team).user(actor).status("ACTIVE").role(TeamStaffRole.ASSISTANT_COACH).build();
        Player player = Player.builder().id(15L).team(team).membershipStatus("ACTIVE").build();
        TeamDivision division = TeamDivision.builder().id(22L).team(team).name("U18").build();

        when(userRepository.findById(7L)).thenReturn(Optional.of(actor));
        when(playerRepository.findById(15L)).thenReturn(Optional.of(player));
        when(teamDivisionRepository.findById(22L)).thenReturn(Optional.of(division));
        when(teamStaffRepository.findByUserIdAndTeamId(7L, 3L)).thenReturn(Optional.of(staff));
        when(teamStaffRepository.findById(8L)).thenReturn(Optional.of(staff));
        when(coachDivisionScopeRepository.existsByTeamStaffIdAndDivisionId(8L, 22L)).thenReturn(false);

        assertThrows(AccessDeniedException.class, () -> service.reassignPlayerDivision(15L, 22L, 7L));
    }

    // ─── getUserByEmail() ───

    @Test
    void getUserByEmail_shouldReturnUser() {
        User user = User.builder().id(1L).email("x@test.com").build();
        when(userRepository.findByEmail("x@test.com")).thenReturn(Optional.of(user));

        User result = service.getUserByEmail("x@test.com");

        assertEquals(1L, result.getId());
    }

    @Test
    void getUserByEmail_shouldThrowWhenNotFound() {
        when(userRepository.findByEmail("none@test.com")).thenReturn(Optional.empty());

        assertThrows(RuntimeException.class, () -> service.getUserByEmail("none@test.com"));
    }

    // ─── getTeamStaffByUserIdAndTeamId() ───

    @Test
    void getTeamStaffByUserIdAndTeamId_shouldReturnStaff() {
        TeamStaff staff = TeamStaff.builder().id(99L).build();
        when(teamStaffRepository.findByUserIdAndTeamId(1L, 2L)).thenReturn(Optional.of(staff));

        TeamStaff result = service.getTeamStaffByUserIdAndTeamId(1L, 2L);

        assertEquals(99L, result.getId());
    }

    @Test
    void getTeamStaffByUserIdAndTeamId_shouldThrowWhenNotFound() {
        when(teamStaffRepository.findByUserIdAndTeamId(1L, 2L)).thenReturn(Optional.empty());

        assertThrows(RuntimeException.class, () -> service.getTeamStaffByUserIdAndTeamId(1L, 2L));
    }

    // ─── getPlayerCardData() ───

    @Test
    void getPlayerCardData_shouldReturnCardMap() {
        User user = User.builder().id(1L).email("p@test.com").build();
        Team team = Team.builder().id(2L).name("Team A").build();
        Player player = Player.builder().id(10L).user(user).team(team)
                .firstName("Jon").lastName("Snow").build();
        PlayerCard card = PlayerCard.builder().id(100L).cardNumber("PC-000010")
                .status("ACTIVE").paymentStatus("PAID").build();

        when(userRepository.findByEmail("p@test.com")).thenReturn(Optional.of(user));
        when(playerRepository.findByUserIdAndTeamId(1L, 2L)).thenReturn(Optional.of(player));
        when(playerCardRepository.findByPlayerId(10L)).thenReturn(Optional.of(card));

        java.util.Map<String, Object> result = service.getPlayerCardData("p@test.com", 2L);

        assertEquals(100L, result.get("cardId"));
        assertEquals("PC-000010", result.get("cardNumber"));
        assertEquals("ACTIVE", result.get("status"));
        assertEquals("PAID", result.get("paymentStatus"));
        assertEquals(2L, result.get("teamId"));
        assertEquals("Team A", result.get("teamName"));
    }

    @Test
    void getPlayerCardData_shouldThrowWhenPlayerNotOnTeam() {
        User user = User.builder().id(1L).email("p@test.com").build();
        when(userRepository.findByEmail("p@test.com")).thenReturn(Optional.of(user));
        when(playerRepository.findByUserIdAndTeamId(1L, 2L)).thenReturn(Optional.empty());

        assertThrows(RuntimeException.class, () -> service.getPlayerCardData("p@test.com", 2L));
    }

    @Test
    void getPlayerCardData_shouldThrowWhenNoCard() {
        User user = User.builder().id(1L).email("p@test.com").build();
        Team team = Team.builder().id(2L).name("T").build();
        Player player = Player.builder().id(10L).team(team).firstName("J").lastName("S").build();
        when(userRepository.findByEmail("p@test.com")).thenReturn(Optional.of(user));
        when(playerRepository.findByUserIdAndTeamId(1L, 2L)).thenReturn(Optional.of(player));
        when(playerCardRepository.findByPlayerId(10L)).thenReturn(Optional.empty());

        assertThrows(RuntimeException.class, () -> service.getPlayerCardData("p@test.com", 2L));
    }
}
