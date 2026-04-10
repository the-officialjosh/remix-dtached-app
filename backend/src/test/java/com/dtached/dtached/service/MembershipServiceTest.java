package com.dtached.dtached.service;

import com.dtached.dtached.model.*;
import com.dtached.dtached.model.enums.*;
import com.dtached.dtached.repository.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MembershipServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private PlayerRepository playerRepository;
    @Mock private PlayerCardRepository playerCardRepository;
    @Mock private PlayerDivisionAssignmentRepository playerDivisionAssignmentRepository;
    @Mock private TeamStaffRepository teamStaffRepository;
    @Mock private CoachDivisionScopeRepository coachDivisionScopeRepository;
    @Mock private TeamDivisionRepository teamDivisionRepository;
    @Mock private TeamRepository teamRepository;
    @Mock private AuditService auditService;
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
        User user = User.builder().id(1L).firstName("John").lastName("Doe").accountType(AccountType.PLAYER).build();
        Team team = Team.builder().id(10L).name("Lions").build();
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(teamRepository.findById(10L)).thenReturn(Optional.of(team));
        when(playerRepository.findByUserIdAndTeamId(1L, 10L)).thenReturn(Optional.empty());
        when(playerRepository.save(any(Player.class))).thenAnswer(i -> {
            Player p = i.getArgument(0); p.setId(100L); return p;
        });
        when(playerCardRepository.save(any(PlayerCard.class))).thenAnswer(i -> i.getArgument(0));

        Player result = service.joinTeamAsPlayer(1L, 10L, List.of());

        assertEquals("PENDING_APPROVAL", result.getMembershipStatus());
        assertEquals("FREE_AGENT", result.getStatus());
        verify(playerCardRepository).save(any(PlayerCard.class));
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
}
