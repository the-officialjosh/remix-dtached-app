package com.dtached.dtached.service;

import com.dtached.dtached.model.*;
import com.dtached.dtached.repository.*;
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

@ExtendWith(MockitoExtension.class)
class InviteServiceTest {

    @Mock private TeamInviteRepository teamInviteRepository;
    @Mock private InviteRedemptionRepository inviteRedemptionRepository;
    @Mock private TeamStaffRepository teamStaffRepository;
    @Mock private TeamDivisionRepository teamDivisionRepository;
    @Mock private TeamRepository teamRepository;
    @Mock private UserRepository userRepository;
    @Mock private MembershipService membershipService;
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

    // ─── sendInvite() (delegates to sendDirectInvite) ───

    @Test
    void sendInvite_shouldCreateInvite() {
        User coach = buildUser(1L, "coach@test.com");
        User target = buildUser(2L, "player@test.com");
        Team team = buildTeam(1L, "Tigers", "APPROVED");
        when(userRepository.findByEmail("coach@test.com")).thenReturn(Optional.of(coach));
        when(userRepository.findByEmail("player@test.com")).thenReturn(Optional.of(target));
        when(teamStaffRepository.findByUserId(1L)).thenReturn(List.of(buildStaff(coach, team)));
        when(teamInviteRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        TeamInvite result = inviteService.sendInvite("coach@test.com", 1L, "player@test.com");

        assertEquals("PENDING_ACCEPTANCE", result.getStatus());
        assertNotNull(result.getInviteCode());
        assertTrue(result.getInviteCode().startsWith("DIR-"));
    }

    @Test
    void sendInvite_shouldRejectIfNotStaffOnTeam() {
        User coach = buildUser(1L, "coach@test.com");
        when(userRepository.findByEmail("coach@test.com")).thenReturn(Optional.of(coach));
        when(teamStaffRepository.findByUserId(1L)).thenReturn(List.of());

        assertThrows(RuntimeException.class,
                () -> inviteService.sendInvite("coach@test.com", 1L, "p@test.com"));
    }

    @Test
    void sendInvite_shouldRejectIfTeamNotApproved() {
        User coach = buildUser(1L, "coach@test.com");
        Team team = buildTeam(1L, "Pending Team", "PENDING");
        when(userRepository.findByEmail("coach@test.com")).thenReturn(Optional.of(coach));
        when(teamStaffRepository.findByUserId(1L)).thenReturn(List.of(buildStaff(coach, team)));

        assertThrows(IllegalStateException.class,
                () -> inviteService.sendInvite("coach@test.com", 1L, "p@test.com"));
    }

    @Test
    void sendInvite_shouldCreateInviteEvenIfTargetUserNotFound() {
        User coach = buildUser(1L, "coach@test.com");
        Team team = buildTeam(1L, "Tigers", "APPROVED");
        when(userRepository.findByEmail("coach@test.com")).thenReturn(Optional.of(coach));
        when(teamStaffRepository.findByUserId(1L)).thenReturn(List.of(buildStaff(coach, team)));
        when(userRepository.findByEmail("unknown@test.com")).thenReturn(Optional.empty());
        when(teamInviteRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        TeamInvite result = inviteService.sendInvite("coach@test.com", 1L, "unknown@test.com");

        assertEquals("PENDING_ACCEPTANCE", result.getStatus());
        assertNotNull(result.getInviteCode());
    }

    // ─── acceptInvite() → redeemInvite() ───

    @Test
    void acceptInvite_shouldRedeemViaDivisionCode() {
        Team team = buildTeam(1L, "Team", "APPROVED");
        User user = buildUser(5L, "player@test.com");
        Player player = Player.builder().id(10L).user(user).membershipStatus("PENDING_APPROVAL").build();
        TeamDivision div = TeamDivision.builder().id(1L).name("Elite").team(team).status("ACTIVE").playerInviteCode("DIV-ABC").build();

        when(userRepository.findByEmail("player@test.com")).thenReturn(Optional.of(user));
        when(teamDivisionRepository.findByPlayerInviteCode("DIV-ABC")).thenReturn(Optional.of(div));
        when(teamDivisionRepository.incrementPlayerCodeUseCount(1L)).thenReturn(1);
        when(membershipService.joinTeamAsPlayer(5L, 1L, List.of(1L))).thenReturn(player);

        String result = inviteService.acceptInvite("player@test.com", "DIV-ABC");

        assertNotNull(result);
        verify(membershipService).joinTeamAsPlayer(5L, 1L, List.of(1L));
        verify(teamDivisionRepository).incrementPlayerCodeUseCount(1L);
    }

    @Test
    void acceptInvite_shouldRedeemViaTeamInvite() {
        Team team = buildTeam(1L, "Team", "APPROVED");
        User user = buildUser(5L, "player@test.com");
        Player player = Player.builder().id(10L).user(user).membershipStatus("PENDING_APPROVAL").build();
        TeamInvite invite = TeamInvite.builder()
                .inviteCode("INV-ABC123").team(team).status("PENDING")
                .maxUses(10).useCount(0)
                .expiresAt(LocalDateTime.now().plusDays(1)).build();

        when(userRepository.findByEmail("player@test.com")).thenReturn(Optional.of(user));
        when(teamDivisionRepository.findByPlayerInviteCode("INV-ABC123")).thenReturn(Optional.empty());
        when(teamDivisionRepository.findByCoachInviteCode("INV-ABC123")).thenReturn(Optional.empty());
        when(teamInviteRepository.findByInviteCode("INV-ABC123")).thenReturn(Optional.of(invite));
        when(membershipService.joinTeamAsPlayer(5L, 1L, List.of())).thenReturn(player);
        when(inviteRedemptionRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(teamInviteRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        String result = inviteService.acceptInvite("player@test.com", "INV-ABC123");

        assertNotNull(result);
        verify(membershipService).joinTeamAsPlayer(5L, 1L, List.of());
    }

    @Test
    void acceptInvite_shouldRejectExpiredInvite() {
        User user = buildUser(5L, "p@test.com");
        TeamInvite invite = TeamInvite.builder()
                .inviteCode("INV-OLD").status("PENDING")
                .maxUses(10).useCount(0)
                .expiresAt(LocalDateTime.now().minusDays(1)).build();

        when(userRepository.findByEmail("p@test.com")).thenReturn(Optional.of(user));
        when(teamDivisionRepository.findByPlayerInviteCode("INV-OLD")).thenReturn(Optional.empty());
        when(teamDivisionRepository.findByCoachInviteCode("INV-OLD")).thenReturn(Optional.empty());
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

        when(userRepository.findByEmail("p@test.com")).thenReturn(Optional.of(user));
        when(teamDivisionRepository.findByPlayerInviteCode("INV-USED")).thenReturn(Optional.empty());
        when(teamDivisionRepository.findByCoachInviteCode("INV-USED")).thenReturn(Optional.empty());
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

        when(userRepository.findByEmail("wrong@test.com")).thenReturn(Optional.of(user));
        when(teamDivisionRepository.findByPlayerInviteCode("INV-EMAIL")).thenReturn(Optional.empty());
        when(teamDivisionRepository.findByCoachInviteCode("INV-EMAIL")).thenReturn(Optional.empty());
        when(teamInviteRepository.findByInviteCode("INV-EMAIL")).thenReturn(Optional.of(invite));

        assertThrows(IllegalStateException.class,
                () -> inviteService.acceptInvite("wrong@test.com", "INV-EMAIL"));
    }

    @Test
    void acceptInvite_shouldRejectIfUserNotFound() {
        when(userRepository.findByEmail("ghost@test.com")).thenReturn(Optional.empty());

        assertThrows(RuntimeException.class,
                () -> inviteService.acceptInvite("ghost@test.com", "ANY-CODE"));
    }

    // ─── revokeInvite() ───

    @Test
    void revokeInvite_shouldSetStatusRevoked() {
        User coach = buildUser(1L, "coach@test.com");
        Team team = buildTeam(1L, "Team", "APPROVED");
        TeamInvite invite = TeamInvite.builder()
                .id(10L).team(team).status("PENDING").build();

        when(userRepository.findByEmail("coach@test.com")).thenReturn(Optional.of(coach));
        when(teamStaffRepository.findByUserId(1L)).thenReturn(List.of(buildStaff(coach, team)));
        when(teamInviteRepository.findById(10L)).thenReturn(Optional.of(invite));

        inviteService.revokeInvite("coach@test.com", 1L, 10L);

        assertEquals("REVOKED", invite.getStatus());
    }

    @Test
    void revokeInvite_shouldRejectInviteForWrongTeam() {
        User coach = buildUser(1L, "coach@test.com");
        Team team = buildTeam(1L, "Team", "APPROVED");
        Team otherTeam = buildTeam(2L, "Other", "APPROVED");
        TeamInvite invite = TeamInvite.builder()
                .id(10L).team(otherTeam).status("PENDING").build();

        when(userRepository.findByEmail("coach@test.com")).thenReturn(Optional.of(coach));
        when(teamStaffRepository.findByUserId(1L)).thenReturn(List.of(buildStaff(coach, team)));
        when(teamInviteRepository.findById(10L)).thenReturn(Optional.of(invite));

        assertThrows(RuntimeException.class,
                () -> inviteService.revokeInvite("coach@test.com", 1L, 10L));
    }

    // ─── getTeamInvites() ───

    @Test
    void getTeamInvites_shouldReturnInvites() {
        User coach = buildUser(1L, "coach@test.com");
        Team team = buildTeam(1L, "Team", "APPROVED");
        when(userRepository.findByEmail("coach@test.com")).thenReturn(Optional.of(coach));
        when(teamStaffRepository.findByUserId(1L)).thenReturn(List.of(buildStaff(coach, team)));
        when(teamInviteRepository.findByTeamId(1L)).thenReturn(List.of());

        assertEquals(0, inviteService.getTeamInvites("coach@test.com", 1L).size());
    }
}
