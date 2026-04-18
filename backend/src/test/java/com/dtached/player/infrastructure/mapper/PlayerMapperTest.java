package com.dtached.player.infrastructure.mapper;

import com.dtached.player.api.response.PlayerSummaryDTO;
import com.dtached.admin.api.response.StaffPlayerDTO;
import com.dtached.player.domain.entity.Player;
import com.dtached.team.domain.entity.Team;
import com.dtached.auth.domain.entity.User;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import static org.junit.jupiter.api.Assertions.*;
import com.dtached.team.infrastructure.mapper.StaffMapper;

/**
 * Tests that PlayerMapper and StaffMapper emit the consolidated
 * BasePlayerDTO-derived DTOs (PlayerSummaryDTO, StaffPlayerDTO) with the
 * same JSON shape as before the refactor — so the frontend contract
 * does not silently break.
 */
class PlayerMapperTest {

    private final PlayerMapper playerMapper = Mappers.getMapper(PlayerMapper.class);
    private final StaffMapper staffMapper = Mappers.getMapper(StaffMapper.class);

    private Player buildPlayer() {
        Team team = Team.builder().id(11L).name("Wolves").build();
        User user = User.builder().id(7L).email("ref@example.com").build();
        return Player.builder()
                .id(42L)
                .firstName("Jane")
                .lastName("Doe")
                .position("QB")
                .height("5'10\"")
                .weight("160")
                .city("Toronto")
                .provinceState("ON")
                .photoUrl("https://cdn.example.com/jane.png")
                .number(7)
                .isVerified(true)
                .team(team)
                .user(user)
                .build();
    }

    @Test
    void toSummaryDTO_emitsBasePlayerFields() {
        Player player = buildPlayer();

        PlayerSummaryDTO dto = playerMapper.toSummaryDTO(player);

        assertNotNull(dto);
        assertEquals(42L, dto.getId());
        assertEquals("Jane", dto.getFirstName());
        assertEquals("Doe", dto.getLastName());
        assertEquals("QB", dto.getPosition());
        assertEquals("https://cdn.example.com/jane.png", dto.getPhotoUrl());
        assertEquals("5'10\"", dto.getHeight());
        assertEquals("160", dto.getWeight());
        assertEquals("Toronto", dto.getCity());
        assertEquals("ON", dto.getProvince());
    }

    @Test
    void toStaffPlayerDTO_emitsBasePlayerFieldsAndStaffFields() {
        Player player = buildPlayer();

        StaffPlayerDTO dto = staffMapper.toStaffPlayerDTO(player);

        assertNotNull(dto);
        assertEquals(42L, dto.getId());
        assertEquals("Jane", dto.getFirstName());
        assertEquals("Doe", dto.getLastName());
        assertEquals("QB", dto.getPosition());
        assertEquals("https://cdn.example.com/jane.png", dto.getPhotoUrl());
        // Staff-only fields
        assertEquals("ref@example.com", dto.getEmail());
        assertEquals(7, dto.getNumber());
        assertEquals(Boolean.TRUE, dto.getIsVerified());
        assertEquals("Wolves", dto.getTeam());
    }

    @Test
    void toSummaryDTO_nullTeamAndUser_mapsSafely() {
        Player p = Player.builder()
                .id(1L)
                .firstName("A")
                .lastName("B")
                .position("WR")
                .build();

        PlayerSummaryDTO dto = playerMapper.toSummaryDTO(p);

        assertEquals("A", dto.getFirstName());
        assertEquals("B", dto.getLastName());
        assertEquals("WR", dto.getPosition());
        assertNull(dto.getHeight());
        assertNull(dto.getPhotoUrl());
    }
}
