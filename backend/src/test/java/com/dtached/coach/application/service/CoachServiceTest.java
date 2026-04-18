package com.dtached.coach.application.service;

import com.dtached.team.api.response.CoachTeamDTO;
import com.dtached.auth.domain.exception.UserNotFoundException;
import com.dtached.team.infrastructure.mapper.TeamMapper;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.auth.domain.entity.User;
import com.dtached.shared.domain.enums.TeamStaffRole;
import com.dtached.team.infrastructure.repository.TeamStaffRepository;
import com.dtached.auth.infrastructure.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CoachServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private TeamStaffRepository teamStaffRepository;
    @Mock private TeamMapper teamMapper;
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

        UserNotFoundException ex = assertThrows(UserNotFoundException.class,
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

        CoachTeamDTO dtoA = CoachTeamDTO.builder()
                .id(1L).name("Team Alpha").teamTag("ALPHA").city("Montreal").role("HEAD_COACH").build();
        CoachTeamDTO dtoB = CoachTeamDTO.builder()
                .id(2L).name("Team Beta").teamTag("BETA").city("Montreal").role("ASSISTANT_COACH").build();

        when(userRepository.findByEmail("coach@test.com")).thenReturn(Optional.of(user));
        when(teamStaffRepository.findByUserId(10L)).thenReturn(List.of(staffA, staffB));
        when(teamMapper.toCoachTeamDTO(teamA, "HEAD_COACH")).thenReturn(dtoA);
        when(teamMapper.toCoachTeamDTO(teamB, "ASSISTANT_COACH")).thenReturn(dtoB);

        List<CoachTeamDTO> result = coachService.getMyTeamsData("coach@test.com");

        assertEquals(2, result.size());

        CoachTeamDTO first = result.get(0);
        assertEquals(1L, first.getId());
        assertEquals("Team Alpha", first.getName());
        assertEquals("ALPHA", first.getTeamTag());
        assertEquals("Montreal", first.getCity());
        assertEquals("HEAD_COACH", first.getRole());

        CoachTeamDTO second = result.get(1);
        assertEquals(2L, second.getId());
        assertEquals("ASSISTANT_COACH", second.getRole());
    }

    @Test
    void getMyTeamsData_shouldReturnEmptyListWhenNoStaffEntries() {
        User user = buildUser(10L, "coach@test.com");
        when(userRepository.findByEmail("coach@test.com")).thenReturn(Optional.of(user));
        when(teamStaffRepository.findByUserId(10L)).thenReturn(List.of());

        List<CoachTeamDTO> result = coachService.getMyTeamsData("coach@test.com");

        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    @Test
    void getMyTeamsData_shouldThrowWhenUserNotFound() {
        when(userRepository.findByEmail("ghost@test.com")).thenReturn(Optional.empty());

        assertThrows(UserNotFoundException.class,
                () -> coachService.getMyTeamsData("ghost@test.com"));
    }
}
