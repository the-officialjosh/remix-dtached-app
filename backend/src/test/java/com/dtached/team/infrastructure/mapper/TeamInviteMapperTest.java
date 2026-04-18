package com.dtached.team.infrastructure.mapper;

import com.dtached.team.api.response.TeamInviteDTO;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamInvite;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import com.dtached.team.infrastructure.mapper.TeamInviteMapper;

class TeamInviteMapperTest {

    private final TeamInviteMapper mapper = Mappers.getMapper(TeamInviteMapper.class);

    private Team buildTeam(Long id, String name) {
        return Team.builder().id(id).name(name).build();
    }

    private TeamInvite buildInvite(Long id, String code, String status, Team team) {
        return TeamInvite.builder()
                .id(id)
                .inviteCode(code)
                .status(status)
                .team(team)
                .email("player@test.com")
                .targetAccountType("PLAYER")
                .targetRole("PLAYER")
                .createdAt(LocalDateTime.of(2026, 1, 1, 10, 0))
                .expiresAt(LocalDateTime.of(2026, 2, 1, 10, 0))
                .maxUses(1)
                .useCount(0)
                .build();
    }

    @Test
    void toDTO_shouldReturnNullForNullInput() {
        assertNull(mapper.toDTO(null));
    }

    @Test
    void toDTO_shouldMapAllFields() {
        Team team = buildTeam(5L, "Raptors FC");
        TeamInvite invite = buildInvite(99L, "ABC-123", "PENDING", team);

        TeamInviteDTO dto = mapper.toDTO(invite);

        assertNotNull(dto);
        assertEquals(99L, dto.getId());
        assertEquals("ABC-123", dto.getInviteCode());
        assertEquals("PENDING", dto.getStatus());
        assertEquals(5L, dto.getTeamId());
        assertEquals("Raptors FC", dto.getTeamName());
        assertEquals("player@test.com", dto.getEmail());
        assertEquals("PLAYER", dto.getTargetAccountType());
        assertEquals("PLAYER", dto.getTargetRole());
        assertNotNull(dto.getCreatedAt());
        assertNotNull(dto.getExpiresAt());
        assertEquals(1, dto.getMaxUses());
        assertEquals(0, dto.getUseCount());
    }

    @Test
    void toDTOList_shouldMapListCorrectly() {
        Team team = buildTeam(1L, "Lions");
        TeamInvite inv1 = buildInvite(1L, "CODE-1", "PENDING", team);
        TeamInvite inv2 = buildInvite(2L, "CODE-2", "USED", team);

        List<TeamInviteDTO> dtos = mapper.toDTOList(List.of(inv1, inv2));

        assertEquals(2, dtos.size());
        assertEquals("CODE-1", dtos.get(0).getInviteCode());
        assertEquals("CODE-2", dtos.get(1).getInviteCode());
    }

    @Test
    void toDTOList_shouldReturnNullForNullInput() {
        assertNull(mapper.toDTOList(null));
    }
}
