package com.dtached.service;

import com.dtached.model.Team;
import com.dtached.model.TeamStaff;
import com.dtached.model.User;
import com.dtached.model.enums.TeamStaffRole;
import com.dtached.repository.TeamStaffRepository;
import com.dtached.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CoachServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private TeamStaffRepository teamStaffRepository;
    @InjectMocks private CoachService coachService;

    private User buildUser(Long id, String email) {
        return User.builder().id(id).email(email).firstName("Coach").lastName("Test").build();
    }

    private Team buildTeam(Long id, String name, String tag) {
        return Team.builder().id(id).name(name).teamTag(tag).city("Montreal").build();
    }

    // ─── getUserByEmail() ───

    @Test
    void getUserByEmail_shouldReturnUser() {
        User user = buildUser(1L, "coach@test.com");
        when(userRepository.findByEmail("coach@test.com")).thenReturn(Optional.of(user));

        User result = coachService.getUserByEmail("coach@test.com");

        assertEquals(1L, result.getId());
        assertEquals("coach@test.com", result.getEmail());
    }

    @Test
    void getUserByEmail_shouldThrowWhenNotFound() {
        when(userRepository.findByEmail("nobody@test.com")).thenReturn(Optional.empty());

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> coachService.getUserByEmail("nobody@test.com"));
        assertEquals("User not found", ex.getMessage());
    }

    // ─── getMyTeamsData() ───

    @Test
    void getMyTeamsData_shouldReturnMappedTeamList() {
        User user = buildUser(10L, "coach@test.com");
        Team teamA = buildTeam(1L, "Team Alpha", "ALPHA");
        Team teamB = buildTeam(2L, "Team Beta", "BETA");

        TeamStaff staffA = TeamStaff.builder()
                .id(100L).user(user).team(teamA).role(TeamStaffRole.HEAD_COACH).build();
        TeamStaff staffB = TeamStaff.builder()
                .id(101L).user(user).team(teamB).role(TeamStaffRole.ASSISTANT_COACH).build();

        when(userRepository.findByEmail("coach@test.com")).thenReturn(Optional.of(user));
        when(teamStaffRepository.findByUserId(10L)).thenReturn(List.of(staffA, staffB));

        List<Map<String, Object>> result = coachService.getMyTeamsData("coach@test.com");

        assertEquals(2, result.size());

        Map<String, Object> first = result.get(0);
        assertEquals(1L, first.get("id"));
        assertEquals(1L, first.get("teamId"));
        assertEquals("Team Alpha", first.get("name"));
        assertEquals("Team Alpha", first.get("teamName"));
        assertEquals("ALPHA", first.get("teamTag"));
        assertEquals("Montreal", first.get("city"));
        assertEquals("HEAD_COACH", first.get("role"));

        Map<String, Object> second = result.get(1);
        assertEquals(2L, second.get("id"));
        assertEquals("ASSISTANT_COACH", second.get("role"));
    }

    @Test
    void getMyTeamsData_shouldReturnEmptyListWhenNoStaffEntries() {
        User user = buildUser(10L, "coach@test.com");
        when(userRepository.findByEmail("coach@test.com")).thenReturn(Optional.of(user));
        when(teamStaffRepository.findByUserId(10L)).thenReturn(List.of());

        List<Map<String, Object>> result = coachService.getMyTeamsData("coach@test.com");

        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    @Test
    void getMyTeamsData_shouldThrowWhenUserNotFound() {
        when(userRepository.findByEmail("ghost@test.com")).thenReturn(Optional.empty());

        assertThrows(RuntimeException.class,
                () -> coachService.getMyTeamsData("ghost@test.com"));
    }
}
