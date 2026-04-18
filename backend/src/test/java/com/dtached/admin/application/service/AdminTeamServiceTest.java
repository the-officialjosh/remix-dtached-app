package com.dtached.admin.application.service;


import com.dtached.audit.application.service.AuditService;
import com.dtached.admin.api.request.AdminTeamUpsertRequest;
import com.dtached.team.api.response.TeamDTO;
import com.dtached.team.infrastructure.mapper.TeamMapper;
import com.dtached.player.domain.entity.Player;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.shared.domain.enums.TeamStaffRole;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.team.infrastructure.repository.TeamRepository;
import com.dtached.team.infrastructure.repository.TeamStaffRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import com.dtached.team.application.service.TeamDivisionAssignmentService;

@ExtendWith(MockitoExtension.class)
@DisplayName("AdminTeamService")
class AdminTeamServiceTest {

    @Mock private TeamRepository teamRepository;
    @Mock private PlayerRepository playerRepository;
    @Mock private TeamStaffRepository teamStaffRepository;
    @Mock private TeamMapper teamMapper;
    @Mock private AuditService auditService;
    @Mock private TeamDivisionAssignmentService teamDivisionAssignmentService;

    @InjectMocks private AdminTeamService adminTeamService;

    private Team buildTeam(Long id, String name, String status) {
        return Team.builder().id(id).name(name).status(status).build();
    }

    private TeamDTO buildTeamDTO(Long id, String name, String status) {
        return TeamDTO.builder().id(id).name(name).status(status).build();
    }

    // ─── getAllTeams() ───

    @Nested
    @DisplayName("getAllTeams()")
    class GetAllTeams {

        @Test
        @DisplayName("returns mapped DTOs for all teams")
        void shouldReturnAllTeams() {
            List<Team> teams = List.of(buildTeam(1L, "Alpha", "APPROVED"), buildTeam(2L, "Beta", "PENDING"));
            List<TeamDTO> dtos = List.of(buildTeamDTO(1L, "Alpha", "APPROVED"), buildTeamDTO(2L, "Beta", "PENDING"));
            when(teamRepository.findAll()).thenReturn(teams);
            when(teamMapper.toDTOList(teams)).thenReturn(dtos);

            List<TeamDTO> result = adminTeamService.getAllTeams();

            assertThat(result).hasSize(2);
            assertThat(result.get(0).getName()).isEqualTo("Alpha");
        }
    }

    // ─── createTeam() ───

    @Nested
    @DisplayName("createTeam()")
    class CreateTeam {

        @Test
        @DisplayName("saves team with APPROVED status and creates default division")
        void shouldSaveTeamAndCreateDivision() {
            AdminTeamUpsertRequest req = AdminTeamUpsertRequest.builder()
                    .name("Storm FC")
                    .type("7v7")
                    .city("Montréal")
                    .build();
            Team saved = buildTeam(10L, "Storm FC", "APPROVED");
            TeamDTO dto = buildTeamDTO(10L, "Storm FC", "APPROVED");

            when(teamRepository.save(any(Team.class))).thenReturn(saved);
            when(teamMapper.toDTO(saved)).thenReturn(dto);

            TeamDTO result = adminTeamService.createTeam(req);

            assertThat(result.getName()).isEqualTo("Storm FC");
            assertThat(result.getStatus()).isEqualTo("APPROVED");
            verify(teamDivisionAssignmentService).createDivision(10L, "Elite", null);
            verify(auditService).logAction(eq("TEAMS"), eq(10L), eq("CREATE"), any(), any(), anyString());
        }

        @Test
        @DisplayName("throws IllegalArgumentException when team name is blank")
        void shouldRejectBlankName() {
            AdminTeamUpsertRequest req = AdminTeamUpsertRequest.builder().name("  ").build();

            assertThatThrownBy(() -> adminTeamService.createTeam(req))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Team name");
        }
    }

    // ─── approveTeam() ───

    @Nested
    @DisplayName("approveTeam()")
    class ApproveTeam {

        @Test
        @DisplayName("sets status to APPROVED and generates tag when missing")
        void shouldApproveTeamAndGenerateTag() {
            Team team = buildTeam(5L, "Blaze", "PENDING");
            team.setTeamTag(null);
            TeamDTO dto = buildTeamDTO(5L, "Blaze", "APPROVED");

            when(teamRepository.findById(5L)).thenReturn(Optional.of(team));
            when(teamRepository.save(team)).thenReturn(team);
            when(teamMapper.toDTO(team)).thenReturn(dto);

            TeamDTO result = adminTeamService.approveTeam(5L);

            assertThat(result.getStatus()).isEqualTo("APPROVED");
            assertThat(team.getTeamTag()).isNotBlank();
            verify(auditService).logAction(eq("TEAMS"), eq(5L), eq("APPROVE"), any(), any(), anyString());
        }

        @Test
        @DisplayName("throws RuntimeException when team not found")
        void shouldThrowWhenTeamNotFound() {
            when(teamRepository.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> adminTeamService.approveTeam(999L))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessageContaining("Team not found");
        }
    }

    // ─── rejectTeam() ───

    @Nested
    @DisplayName("rejectTeam()")
    class RejectTeam {

        @Test
        @DisplayName("sets status to REJECTED and logs audit action")
        void shouldRejectTeam() {
            Team team = buildTeam(6L, "Ghost", "PENDING");
            TeamDTO dto = buildTeamDTO(6L, "Ghost", "REJECTED");

            when(teamRepository.findById(6L)).thenReturn(Optional.of(team));
            when(teamRepository.save(team)).thenReturn(team);
            when(teamMapper.toDTO(team)).thenReturn(dto);

            TeamDTO result = adminTeamService.rejectTeam(6L);

            assertThat(team.getStatus()).isEqualTo("REJECTED");
            assertThat(result.getStatus()).isEqualTo("REJECTED");
            verify(auditService).logAction(eq("TEAMS"), eq(6L), eq("REJECT"), any(), any(), anyString());
        }
    }

    // ─── deleteTeam() ───

    @Nested
    @DisplayName("deleteTeam()")
    class DeleteTeam {

        @Test
        @DisplayName("removes staff, unlinks players, deletes team, and logs audit")
        void shouldDeleteTeamWithCascade() {
            Team team = buildTeam(7L, "Titan", "APPROVED");
            TeamStaff staff = TeamStaff.builder().id(1L).team(team).role(TeamStaffRole.HEAD_COACH).build();
            Player player = Player.builder().id(2L).team(team).status("ON_TEAM")
                    .firstName("John").lastName("Doe").build();

            when(teamRepository.findById(7L)).thenReturn(Optional.of(team));
            when(teamStaffRepository.findByTeamId(7L)).thenReturn(List.of(staff));
            when(playerRepository.findByTeamId(7L)).thenReturn(List.of(player));

            adminTeamService.deleteTeam(7L);

            verify(teamStaffRepository).delete(staff);
            ArgumentCaptor<Player> playerCaptor = ArgumentCaptor.forClass(Player.class);
            verify(playerRepository).save(playerCaptor.capture());
            assertThat(playerCaptor.getValue().getTeam()).isNull();
            assertThat(playerCaptor.getValue().getStatus()).isEqualTo("FREE_AGENT");
            verify(teamRepository).delete(team);
            verify(auditService).logAction(eq("TEAMS"), eq(7L), eq("DELETE"), any(), any(), anyString());
        }

        @Test
        @DisplayName("throws RuntimeException when team does not exist")
        void shouldThrowWhenTeamNotFound() {
            when(teamRepository.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> adminTeamService.deleteTeam(999L))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessageContaining("Team not found");
        }
    }

    // ─── removeTeamStaff() ───

    @Nested
    @DisplayName("removeTeamStaff()")
    class RemoveTeamStaff {

        @Test
        @DisplayName("deletes staff when staff belongs to the given team")
        void shouldDeleteStaffWhenOnTeam() {
            Team team = buildTeam(8L, "Thunder", "APPROVED");
            TeamStaff staff = TeamStaff.builder().id(20L).team(team).role(TeamStaffRole.ASSISTANT_COACH).build();

            when(teamStaffRepository.findById(20L)).thenReturn(Optional.of(staff));

            adminTeamService.removeTeamStaff(8L, 20L);

            verify(teamStaffRepository).delete(staff);
        }

        @Test
        @DisplayName("throws IllegalArgumentException when staff belongs to a different team")
        void shouldThrowWhenStaffOnDifferentTeam() {
            Team otherTeam = buildTeam(99L, "Other", "APPROVED");
            TeamStaff staff = TeamStaff.builder().id(20L).team(otherTeam).role(TeamStaffRole.HEAD_COACH).build();

            when(teamStaffRepository.findById(20L)).thenReturn(Optional.of(staff));

            assertThatThrownBy(() -> adminTeamService.removeTeamStaff(8L, 20L))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Staff not on this team");
        }

        @Test
        @DisplayName("throws RuntimeException when staff record does not exist")
        void shouldThrowWhenStaffNotFound() {
            when(teamStaffRepository.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> adminTeamService.removeTeamStaff(8L, 999L))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessageContaining("Staff not found");
        }
    }
}
