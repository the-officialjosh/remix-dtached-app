package com.dtached.team.application.service;

import com.dtached.player.domain.entity.Player;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamDivision;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.auth.domain.entity.User;
import com.dtached.team.infrastructure.repository.TeamDivisionRepository;
import com.dtached.shared.domain.enums.TeamStaffRole;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import com.dtached.auth.application.service.UserService;
import com.dtached.auth.domain.entity.User;
import com.dtached.team.application.service.CoachMembershipService;
import com.dtached.team.application.service.DivisionInviteService;
import com.dtached.team.application.service.PlayerMembershipService;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamDivision;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.team.infrastructure.repository.TeamDivisionRepository;
import com.dtached.player.domain.entity.Player;

@ExtendWith(MockitoExtension.class)
class DivisionInviteServiceTest {

    @Mock private TeamDivisionRepository teamDivisionRepository;
    @Mock private UserService userService;
    @Mock private PlayerMembershipService playerMembershipService;
    @Mock private CoachMembershipService coachMembershipService;

    @InjectMocks private DivisionInviteService divisionInviteService;

    private User buildUser(Long id, String email) {
        return User.builder().id(id).email(email).build();
    }

    private Team buildTeam(Long id, String name) {
        return Team.builder().id(id).name(name).status("APPROVED").rosterLocked(false).build();
    }

    // ─── getInviteInfo() ─────────────────────────────────────────

    @Test
    void getInviteInfo_returnsPlayerInfo_whenPlayerCodeMatches() {
        Team team = buildTeam(1L, "Tigers");
        TeamDivision div = TeamDivision.builder()
                .id(1L).name("Elite").team(team).status("ACTIVE")
                .playerInviteCode("PLYR-ABC").playerCodeUseCount(2).playerCodeMaxUses(10)
                .build();

        when(teamDivisionRepository.findByPlayerInviteCode("PLYR-ABC")).thenReturn(Optional.of(div));

        Optional<Map<String, Object>> result = divisionInviteService.getInviteInfo("PLYR-ABC");

        assertTrue(result.isPresent());
        assertEquals("PLAYER", result.get().get("targetAccountType"));
        assertEquals("DIVISION", result.get().get("inviteType"));
        assertEquals("Tigers", result.get().get("teamName"));
        assertEquals(true, result.get().get("isActive"));
    }

    @Test
    void getInviteInfo_returnsCoachInfo_whenCoachCodeMatches() {
        Team team = buildTeam(1L, "Tigers");
        TeamDivision div = TeamDivision.builder()
                .id(1L).name("Elite").team(team).status("ACTIVE")
                .coachInviteCode("COACH-XYZ").coachCodeUseCount(0).coachCodeMaxUses(5)
                .build();

        when(teamDivisionRepository.findByPlayerInviteCode("COACH-XYZ")).thenReturn(Optional.empty());
        when(teamDivisionRepository.findByCoachInviteCode("COACH-XYZ")).thenReturn(Optional.of(div));

        Optional<Map<String, Object>> result = divisionInviteService.getInviteInfo("COACH-XYZ");

        assertTrue(result.isPresent());
        assertEquals("COACH", result.get().get("targetAccountType"));
    }

    @Test
    void getInviteInfo_returnsEmpty_whenNoMatch() {
        when(teamDivisionRepository.findByPlayerInviteCode("UNKNOWN")).thenReturn(Optional.empty());
        when(teamDivisionRepository.findByCoachInviteCode("UNKNOWN")).thenReturn(Optional.empty());

        Optional<Map<String, Object>> result = divisionInviteService.getInviteInfo("UNKNOWN");

        assertTrue(result.isEmpty());
    }

    // ─── redeemInvite(): player code ────────────────────────────

    @Test
    void redeemInvite_playerCode_incrementsAfterJoin() {
        Team team = buildTeam(1L, "Tigers");
        User user = buildUser(5L, "player@test.com");
        Player player = Player.builder().id(10L).user(user).membershipStatus("PENDING_APPROVAL").build();
        TeamDivision div = TeamDivision.builder()
                .id(1L).name("Elite").team(team).status("ACTIVE")
                .playerInviteCode("PLYR-ABC").playerCodeUseCount(2).playerCodeMaxUses(10)
                .build();

        when(userService.findByEmail("player@test.com")).thenReturn(user);
        when(teamDivisionRepository.findByPlayerInviteCode("PLYR-ABC")).thenReturn(Optional.of(div));
        when(playerMembershipService.joinTeamAsPlayer(5L, 1L, List.of(1L))).thenReturn(player);
        when(teamDivisionRepository.incrementPlayerCodeUseCount(1L)).thenReturn(1);

        Optional<Map<String, Object>> result = divisionInviteService.redeemInvite("player@test.com", "PLYR-ABC");

        assertTrue(result.isPresent());
        assertEquals("PLAYER", result.get().get("type"));
        assertEquals(10L, result.get().get("playerId"));

        // #952: the use-count increment happens AFTER the join, so its row lock is no
        // longer held across the join (the removed pessimistic SELECT lock used to be).
        InOrder inOrder = inOrder(playerMembershipService, teamDivisionRepository);
        inOrder.verify(playerMembershipService).joinTeamAsPlayer(5L, 1L, List.of(1L));
        inOrder.verify(teamDivisionRepository).incrementPlayerCodeUseCount(1L);
    }

    @Test
    void redeemInvite_playerCode_rejectsBeforeJoinWhenAlreadyMaxed() {
        Team team = buildTeam(1L, "Tigers");
        User user = buildUser(5L, "player@test.com");
        TeamDivision div = TeamDivision.builder()
                .id(1L).name("Elite").team(team).status("ACTIVE")
                .playerInviteCode("PLYR-FULL").playerCodeUseCount(5).playerCodeMaxUses(5)
                .build();

        when(userService.findByEmail("player@test.com")).thenReturn(user);
        when(teamDivisionRepository.findByPlayerInviteCode("PLYR-FULL")).thenReturn(Optional.of(div));

        assertThrows(IllegalStateException.class,
                () -> divisionInviteService.redeemInvite("player@test.com", "PLYR-FULL"));
        // Cheap pre-check rejects before any join work or increment.
        verify(playerMembershipService, never()).joinTeamAsPlayer(anyLong(), anyLong(), any());
        verify(teamDivisionRepository, never()).incrementPlayerCodeUseCount(anyLong());
    }

    @Test
    void redeemInvite_playerCode_throwsWhenIncrementRaceLoses() {
        Team team = buildTeam(1L, "Tigers");
        User user = buildUser(5L, "player@test.com");
        Player player = Player.builder().id(10L).user(user).membershipStatus("PENDING_APPROVAL").build();
        TeamDivision div = TeamDivision.builder()
                .id(1L).name("Elite").team(team).status("ACTIVE")
                .playerInviteCode("PLYR-RACE").playerCodeUseCount(4).playerCodeMaxUses(5)
                .build();

        when(userService.findByEmail("player@test.com")).thenReturn(user);
        when(teamDivisionRepository.findByPlayerInviteCode("PLYR-RACE")).thenReturn(Optional.of(div));
        when(playerMembershipService.joinTeamAsPlayer(5L, 1L, List.of(1L))).thenReturn(player);
        // Pre-check passes (4 < 5) but a concurrent redeemer took the last slot first.
        when(teamDivisionRepository.incrementPlayerCodeUseCount(1L)).thenReturn(0);

        assertThrows(IllegalStateException.class,
                () -> divisionInviteService.redeemInvite("player@test.com", "PLYR-RACE"));
        // The join was attempted; the throw rolls it back (the transaction's job).
        verify(playerMembershipService).joinTeamAsPlayer(5L, 1L, List.of(1L));
    }

    // ─── redeemInvite(): coach code ──────────────────────────────

    @Test
    void redeemInvite_coachCode_createsCoachMembership() {
        Team team = buildTeam(1L, "Tigers");
        User user = buildUser(3L, "coach@test.com");
        TeamStaff staff = TeamStaff.builder().id(20L).user(user).team(team).status("PENDING_APPROVAL").build();
        TeamDivision div = TeamDivision.builder()
                .id(1L).name("Elite").team(team).status("ACTIVE")
                .coachInviteCode("COACH-XYZ").coachCodeMaxUses(3)
                .build();

        when(userService.findByEmail("coach@test.com")).thenReturn(user);
        when(teamDivisionRepository.findByPlayerInviteCode("COACH-XYZ")).thenReturn(Optional.empty());
        when(teamDivisionRepository.findByCoachInviteCode("COACH-XYZ")).thenReturn(Optional.of(div));
        when(coachMembershipService.joinTeamAsCoach(3L, 1L, TeamStaffRole.ASSISTANT_COACH, List.of(1L)))
                .thenReturn(staff);
        when(teamDivisionRepository.incrementCoachCodeUseCount(1L)).thenReturn(1);

        Optional<Map<String, Object>> result = divisionInviteService.redeemInvite("coach@test.com", "COACH-XYZ");

        assertTrue(result.isPresent());
        assertEquals("COACH", result.get().get("type"));
        assertEquals(20L, result.get().get("teamStaffId"));

        InOrder inOrder = inOrder(coachMembershipService, teamDivisionRepository);
        inOrder.verify(coachMembershipService).joinTeamAsCoach(3L, 1L, TeamStaffRole.ASSISTANT_COACH, List.of(1L));
        inOrder.verify(teamDivisionRepository).incrementCoachCodeUseCount(1L);
    }

    @Test
    void redeemInvite_returnsEmpty_whenNoMatch() {
        User user = buildUser(5L, "player@test.com");
        when(userService.findByEmail("player@test.com")).thenReturn(user);
        when(teamDivisionRepository.findByPlayerInviteCode("NOPE")).thenReturn(Optional.empty());
        when(teamDivisionRepository.findByCoachInviteCode("NOPE")).thenReturn(Optional.empty());

        Optional<Map<String, Object>> result = divisionInviteService.redeemInvite("player@test.com", "NOPE");

        assertTrue(result.isEmpty());
    }
}
