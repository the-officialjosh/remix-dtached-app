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
    @Mock private TeamStaffRepository teamStaffRepository;
    @Mock private TeamRepository teamRepository;
    @Mock private PlayerRepository playerRepository;
    @Mock private UserRepository userRepository;
    @Mock private TeamRequestRepository teamRequestRepository;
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

    // ─── sendInvite() ───

    @Test
    void sendInvite_shouldCreateInvite() {
        User coach = buildUser(1L, "coach@test.com");
        Team team = buildTeam(1L, "Tigers", "APPROVED");
        when(userRepository.findByEmail("coach@test.com")).thenReturn(Optional.of(coach));
        when(teamStaffRepository.findByUserId(1L)).thenReturn(List.of(buildStaff(coach, team)));
        when(teamInviteRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        TeamInvite result = inviteService.sendInvite("coach@test.com", 1L, "player@test.com");

        assertEquals("PENDING", result.getStatus());
        assertEquals("player@test.com", result.getEmail());
        assertNotNull(result.getInviteCode());
        assertTrue(result.getInviteCode().startsWith("INV-"));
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

    // ─── acceptInvite() (dynamic invite) ───

    @Test
    void acceptInvite_shouldCreateJoinRequest() {
        Team team = buildTeam(1L, "Team", "APPROVED");
        User user = buildUser(5L, "player@test.com");
        Player player = Player.builder().id(10L).user(user).status("FREE_AGENT").build();
        TeamInvite invite = TeamInvite.builder()
                .inviteCode("INV-ABC123").team(team).status("PENDING")
                .expiresAt(LocalDateTime.now().plusDays(1)).build();

        when(teamInviteRepository.findByInviteCode("INV-ABC123")).thenReturn(Optional.of(invite));
        when(userRepository.findByEmail("player@test.com")).thenReturn(Optional.of(user));
        when(playerRepository.findFirstByUserId(5L)).thenReturn(Optional.of(player));
        when(teamRequestRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        String result = inviteService.acceptInvite("player@test.com", "INV-ABC123");

        assertTrue(result.contains("Team"));
        verify(teamRequestRepository).save(any());
    }

    @Test
    void acceptInvite_shouldCreateTransferIfAlreadyOnTeam() {
        Team oldTeam = buildTeam(1L, "Old", "APPROVED");
        Team newTeam = buildTeam(2L, "New", "APPROVED");
        User user = buildUser(5L, "player@test.com");
        Player player = Player.builder().id(10L).user(user).team(oldTeam).status("ON_TEAM").build();
        TeamInvite invite = TeamInvite.builder()
                .inviteCode("INV-XYZ").team(newTeam).status("PENDING")
                .expiresAt(LocalDateTime.now().plusDays(1)).build();

        when(teamInviteRepository.findByInviteCode("INV-XYZ")).thenReturn(Optional.of(invite));
        when(userRepository.findByEmail("player@test.com")).thenReturn(Optional.of(user));
        when(playerRepository.findFirstByUserId(5L)).thenReturn(Optional.of(player));
        when(teamRequestRepository.save(any())).thenAnswer(i -> {
            TeamRequest r = i.getArgument(0);
            assertEquals("TRANSFER", r.getRequestType());
            return r;
        });

        inviteService.acceptInvite("player@test.com", "INV-XYZ");

        assertEquals("PENDING_TRANSFER", player.getStatus());
    }

    @Test
    void acceptInvite_shouldRejectExpiredInvite() {
        TeamInvite invite = TeamInvite.builder()
                .inviteCode("INV-OLD").status("PENDING")
                .expiresAt(LocalDateTime.now().minusDays(1)).build();
        when(teamInviteRepository.findByInviteCode("INV-OLD")).thenReturn(Optional.of(invite));

        assertThrows(IllegalStateException.class,
                () -> inviteService.acceptInvite("p@test.com", "INV-OLD"));
    }

    @Test
    void acceptInvite_shouldRejectUsedInvite() {
        TeamInvite invite = TeamInvite.builder()
                .inviteCode("INV-USED").status("USED").build();
        when(teamInviteRepository.findByInviteCode("INV-USED")).thenReturn(Optional.of(invite));

        assertThrows(IllegalStateException.class,
                () -> inviteService.acceptInvite("p@test.com", "INV-USED"));
    }

    @Test
    void acceptInvite_shouldRejectWrongEmail() {
        TeamInvite invite = TeamInvite.builder()
                .inviteCode("INV-EMAIL").status("PENDING").email("other@test.com")
                .expiresAt(LocalDateTime.now().plusDays(1)).build();
        when(teamInviteRepository.findByInviteCode("INV-EMAIL")).thenReturn(Optional.of(invite));

        assertThrows(IllegalStateException.class,
                () -> inviteService.acceptInvite("wrong@test.com", "INV-EMAIL"));
    }

    @Test
    void acceptInvite_shouldRejectLockedRoster() {
        Team team = Team.builder().id(1L).name("Team").status("APPROVED").rosterLocked(true).build();
        TeamInvite invite = TeamInvite.builder()
                .inviteCode("INV-LOCK").team(team).status("PENDING")
                .expiresAt(LocalDateTime.now().plusDays(1)).build();
        User user = buildUser(5L, "p@test.com");
        Player player = Player.builder().id(10L).user(user).status("FREE_AGENT").build();

        when(teamInviteRepository.findByInviteCode("INV-LOCK")).thenReturn(Optional.of(invite));
        when(userRepository.findByEmail("p@test.com")).thenReturn(Optional.of(user));
        when(playerRepository.findFirstByUserId(5L)).thenReturn(Optional.of(player));

        assertThrows(IllegalStateException.class,
                () -> inviteService.acceptInvite("p@test.com", "INV-LOCK"));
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
    void revokeInvite_shouldRejectNonPendingInvite() {
        User coach = buildUser(1L, "coach@test.com");
        Team team = buildTeam(1L, "Team", "APPROVED");
        TeamInvite invite = TeamInvite.builder()
                .id(10L).team(team).status("USED").build();

        when(userRepository.findByEmail("coach@test.com")).thenReturn(Optional.of(coach));
        when(teamStaffRepository.findByUserId(1L)).thenReturn(List.of(buildStaff(coach, team)));
        when(teamInviteRepository.findById(10L)).thenReturn(Optional.of(invite));

        assertThrows(IllegalStateException.class,
                () -> inviteService.revokeInvite("coach@test.com", 1L, 10L));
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
