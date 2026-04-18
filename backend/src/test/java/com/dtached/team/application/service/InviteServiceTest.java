package com.dtached.team.application.service;

import com.dtached.player.domain.entity.Player;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamInvite;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.auth.domain.entity.User;
import com.dtached.team.infrastructure.repository.InviteRedemptionRepository;
import com.dtached.team.infrastructure.repository.TeamInviteRepository;
import com.dtached.team.infrastructure.repository.TeamRepository;
import com.dtached.auth.domain.exception.UserNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import com.dtached.auth.application.service.UserService;
import com.dtached.auth.domain.entity.User;
import com.dtached.team.application.service.CoachMembershipService;
import com.dtached.team.application.service.DirectInviteService;
import com.dtached.team.application.service.DivisionInviteService;
import com.dtached.team.application.service.InviteService;
import com.dtached.team.application.service.PlayerMembershipService;
import com.dtached.team.application.service.TeamDivisionAssignmentService;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamInvite;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.team.infrastructure.repository.InviteRedemptionRepository;
import com.dtached.team.infrastructure.repository.TeamInviteRepository;
import com.dtached.team.infrastructure.repository.TeamRepository;
import com.dtached.player.domain.entity.Player;

/**
 * Tests for the InviteService facade.
 *
 * <p>sendInvite/revokeInvite/getTeamInvites delegate to DirectInviteService;
 * acceptInvite delegates to redeemInvite which fans across division + team-invite
 * paths.
 */
@ExtendWith(MockitoExtension.class)
class InviteServiceTest {

    // ─── Collaborators injected into InviteService ──────────────
    @Mock private DivisionInviteService divisionInviteService;
    @Mock private DirectInviteService directInviteService;
    @Mock private TeamInviteRepository teamInviteRepository;
    @Mock private InviteRedemptionRepository inviteRedemptionRepository;
    @Mock private TeamRepository teamRepository;
    @Mock private UserService userService;
    @Mock private PlayerMembershipService playerMembershipService;
    @Mock private CoachMembershipService coachMembershipService;
    @Mock private TeamDivisionAssignmentService teamDivisionAssignmentService;

    @InjectMocks private InviteService inviteService;

    private User buildUser(Long id, String email) {
        return User.builder().id(id).email(email).build();
    }

    private Team buildTeam(Long id, String name, String status) {
        return Team.builder().id(id).name(name).status(status).rosterLocked(false).build();
    }

    private TeamStaff buildStaff(User user, Team team) {
        return TeamStaff.builder().user(user).team(team).build();
    }

    // ─── sendInvite() — delegates to DirectInviteService ────────

    @Test
    void sendInvite_shouldDelegateToDirectInviteService() {
        TeamInvite expected = TeamInvite.builder()
                .inviteCode("DIR-ABCDEFGH").status("PENDING_ACCEPTANCE").build();
        when(directInviteService.sendInvite("coach@test.com", 1L, "player@test.com"))
                .thenReturn(expected);

        TeamInvite result = inviteService.sendInvite("coach@test.com", 1L, "player@test.com");

        assertEquals("PENDING_ACCEPTANCE", result.getStatus());
        assertTrue(result.getInviteCode().startsWith("DIR-"));
        verify(directInviteService).sendInvite("coach@test.com", 1L, "player@test.com");
    }

    // ─── acceptInvite() → redeemInvite(): division code path ────

    @Test
    void acceptInvite_shouldRedeemViaDivisionCode() {
        when(divisionInviteService.redeemInvite("player@test.com", "DIV-ABC"))
                .thenReturn(Optional.of(java.util.Map.of(
                        "message", "Request submitted for Team. Awaiting coach approval.",
                        "teamId", 1L)));

        String result = inviteService.acceptInvite("player@test.com", "DIV-ABC");

        assertNotNull(result);
        verify(divisionInviteService).redeemInvite("player@test.com", "DIV-ABC");
        verify(userService, never()).findByEmail(any());
    }

    // ─── acceptInvite() → redeemInvite(): team invite path ──────

    @Test
    void acceptInvite_shouldRedeemViaTeamInvite() {
        Team team = buildTeam(1L, "Team", "APPROVED");
        User user = buildUser(5L, "player@test.com");
        Player player = Player.builder().id(10L).user(user).membershipStatus("PENDING_APPROVAL").build();
        TeamInvite invite = TeamInvite.builder()
                .inviteCode("INV-ABC123").team(team).status("PENDING")
                .maxUses(10).useCount(0)
                .expiresAt(LocalDateTime.now().plusDays(1)).build();

        when(divisionInviteService.redeemInvite("player@test.com", "INV-ABC123"))
                .thenReturn(Optional.empty());
        when(userService.findByEmail("player@test.com")).thenReturn(user);
        when(teamInviteRepository.findByInviteCode("INV-ABC123")).thenReturn(Optional.of(invite));
        when(playerMembershipService.joinTeamAsPlayer(5L, 1L, List.of())).thenReturn(player);

        String result = inviteService.acceptInvite("player@test.com", "INV-ABC123");

        assertNotNull(result);
        verify(playerMembershipService).joinTeamAsPlayer(5L, 1L, List.of());
    }

    @Test
    void acceptInvite_shouldRejectExpiredInvite() {
        User user = buildUser(5L, "p@test.com");
        TeamInvite invite = TeamInvite.builder()
                .inviteCode("INV-OLD").status("PENDING")
                .maxUses(10).useCount(0)
                .expiresAt(LocalDateTime.now().minusDays(1)).build();

        when(divisionInviteService.redeemInvite("p@test.com", "INV-OLD"))
                .thenReturn(Optional.empty());
        when(userService.findByEmail("p@test.com")).thenReturn(user);
        when(teamInviteRepository.findByInviteCode("INV-OLD")).thenReturn(Optional.of(invite));
        when(teamInviteRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        assertThrows(IllegalStateException.class,
                () -> inviteService.acceptInvite("p@test.com", "INV-OLD"));
    }

    @Test
    void acceptInvite_shouldRejectUsedInvite() {
        User user = buildUser(5L, "p@test.com");
        TeamInvite invite = TeamInvite.builder()
                .inviteCode("INV-USED").status("USED").build();

        when(divisionInviteService.redeemInvite("p@test.com", "INV-USED"))
                .thenReturn(Optional.empty());
        when(userService.findByEmail("p@test.com")).thenReturn(user);
        when(teamInviteRepository.findByInviteCode("INV-USED")).thenReturn(Optional.of(invite));

        assertThrows(IllegalStateException.class,
                () -> inviteService.acceptInvite("p@test.com", "INV-USED"));
    }

    @Test
    void acceptInvite_shouldRejectWrongEmail() {
        User user = buildUser(5L, "wrong@test.com");
        TeamInvite invite = TeamInvite.builder()
                .inviteCode("INV-EMAIL").status("PENDING").email("other@test.com")
                .maxUses(10).useCount(0)
                .expiresAt(LocalDateTime.now().plusDays(1)).build();

        when(divisionInviteService.redeemInvite("wrong@test.com", "INV-EMAIL"))
                .thenReturn(Optional.empty());
        when(userService.findByEmail("wrong@test.com")).thenReturn(user);
        when(teamInviteRepository.findByInviteCode("INV-EMAIL")).thenReturn(Optional.of(invite));

        assertThrows(IllegalStateException.class,
                () -> inviteService.acceptInvite("wrong@test.com", "INV-EMAIL"));
    }

    @Test
    void acceptInvite_shouldRejectIfUserNotFound() {
        when(divisionInviteService.redeemInvite("ghost@test.com", "ANY-CODE"))
                .thenReturn(Optional.empty());
        when(userService.findByEmail("ghost@test.com"))
                .thenThrow(new UserNotFoundException("User not found: ghost@test.com"));

        assertThrows(UserNotFoundException.class,
                () -> inviteService.acceptInvite("ghost@test.com", "ANY-CODE"));
    }

    // ─── revokeInvite() — delegates to DirectInviteService ──────

    @Test
    void revokeInvite_shouldDelegateToDirectInviteService() {
        inviteService.revokeInvite("coach@test.com", 1L, 10L);
        verify(directInviteService).revokeInvite("coach@test.com", 1L, 10L);
    }

    // ─── getTeamInvites() — delegates to DirectInviteService ────

    @Test
    void getTeamInvites_shouldDelegateToDirectInviteService() {
        when(directInviteService.getTeamInvites("coach@test.com", 1L)).thenReturn(List.of());

        assertEquals(0, inviteService.getTeamInvites("coach@test.com", 1L).size());
        verify(directInviteService).getTeamInvites("coach@test.com", 1L);
    }
}
