package com.dtached.team.infrastructure.mapper;

import com.dtached.team.api.response.CoachTeamDTO;
import com.dtached.team.api.response.TeamDTO;
import com.dtached.team.domain.entity.Team;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import com.dtached.team.infrastructure.mapper.TeamMapper;

class TeamMapperTest {

    private final TeamMapper teamMapper = Mappers.getMapper(TeamMapper.class);

    private Team buildTeam(Long id, String name, String tag, String city, String logoUrl) {
        return Team.builder()
                .id(id)
                .name(name)
                .teamTag(tag)
                .city(city)
                .logoUrl(logoUrl)
                .build();
    }

    @Test
    void toCoachTeamDTO_shouldMapAllFields() {
        Team team = buildTeam(42L, "Wolves", "WLVS", "Toronto", "https://cdn.example.com/logo.png");

        CoachTeamDTO dto = teamMapper.toCoachTeamDTO(team, "HEAD_COACH");

        assertNotNull(dto);
        assertEquals(42L, dto.getId());
        assertEquals("Wolves", dto.getName());
        assertEquals("WLVS", dto.getTeamTag());
        assertEquals("Toronto", dto.getCity());
        assertEquals("https://cdn.example.com/logo.png", dto.getLogoUrl());
        assertEquals("HEAD_COACH", dto.getRole());
    }

    @Test
    void toCoachTeamDTO_shouldMapRoleCorrectly() {
        Team team = buildTeam(7L, "Panthers", "PNTH", "Calgary", null);

        CoachTeamDTO dto = teamMapper.toCoachTeamDTO(team, "TEAM_MANAGER");

        assertEquals("TEAM_MANAGER", dto.getRole());
        assertNull(dto.getLogoUrl());
    }

    @Test
    void toDTOList_shouldHandleNullInput() {
        List<TeamDTO> result = teamMapper.toDTOList(null);
        assertNull(result);
    }
}
