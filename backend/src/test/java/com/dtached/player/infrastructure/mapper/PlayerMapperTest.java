package com.dtached.player.infrastructure.mapper;

import com.dtached.player.api.response.PlayerDTO;
import com.dtached.player.api.response.PlayerSummaryDTO;
import com.dtached.admin.api.response.StaffPlayerDTO;
import com.dtached.player.domain.entity.Player;
import com.dtached.shared.util.CardSerialGenerator;
import com.dtached.team.domain.entity.Team;
import com.dtached.auth.domain.entity.User;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import java.lang.reflect.Field;

import static org.junit.jupiter.api.Assertions.*;
import com.dtached.team.infrastructure.mapper.StaffMapper;

/**
 * Tests that PlayerMapper and StaffMapper emit the consolidated
 * BasePlayerDTO-derived DTOs (PlayerSummaryDTO, StaffPlayerDTO) with the
 * same JSON shape as before the refactor — so the frontend contract
 * does not silently break.
 */
class PlayerMapperTest {

    private final PlayerMapper playerMapper = buildPlayerMapper();
    private final StaffMapper staffMapper = Mappers.getMapper(StaffMapper.class);

    /**
     * Build a PlayerMapper with a real CardSerialGenerator wired in.
     * Spring's DI isn't active in a plain unit test, so reflectively inject
     * the generator — otherwise the toDTO() AfterMapping hook NPEs trying
     * to call it. We keep the keys test-stable by using a fixed dummy key.
     */
    private PlayerMapper buildPlayerMapper() {
        PlayerMapper mapper = Mappers.getMapper(PlayerMapper.class);
        try {
            Field f = PlayerMapper.class.getDeclaredField("cardSerialGenerator");
            f.setAccessible(true);
            f.set(mapper, new CardSerialGenerator("test-key"));
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("Could not inject CardSerialGenerator", e);
        }
        return mapper;
    }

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

    // ─── W3b (#688): canonical photoUrl fallback chain ───────────────────
    // Precedence: player.photoUrl  →  player.playerPhotoUrl (legacy)
    //             →  player.user.photoUrl (linked user)  →  null.
    // Verified on both PlayerDTO (used by the main player-detail endpoint)
    // and PlayerSummaryDTO (used by the free-agent browse), because both
    // now run through resolvePhotoUrl() in the mapper.

    @Test
    @SuppressWarnings("deprecation")
    void toDTO_whenPlayerPhotoUrlSet_usesPlayerPhotoUrl() {
        Player p = buildPlayer();
        // photoUrl is already set on buildPlayer() — assert canonical path

        PlayerDTO dto = playerMapper.toDTO(p);

        assertEquals("https://cdn.example.com/jane.png", dto.getPhotoUrl());
        // Legacy fields populated with the same resolved value for
        // back-compat during the expand window.
        assertEquals("https://cdn.example.com/jane.png", dto.getPhoto());
        assertEquals("https://cdn.example.com/jane.png", dto.getPlayerPhotoUrl());
    }

    @Test
    @SuppressWarnings("deprecation")
    void toDTO_whenOnlyLegacyPlayerPhotoUrlSet_fallsBackToLegacyColumn() {
        User user = User.builder().id(7L).email("ref@example.com").build();
        Player p = Player.builder()
                .id(1L)
                .firstName("A")
                .lastName("B")
                .position("WR")
                .photoUrl(null)
                .playerPhotoUrl("https://cdn.example.com/legacy-pose.png")
                .user(user)
                .build();

        PlayerDTO dto = playerMapper.toDTO(p);

        assertEquals("https://cdn.example.com/legacy-pose.png", dto.getPhotoUrl());
        assertEquals("https://cdn.example.com/legacy-pose.png", dto.getPhoto());
        assertEquals("https://cdn.example.com/legacy-pose.png", dto.getPlayerPhotoUrl());
    }

    @Test
    void toDTO_whenOnlyLinkedUserPhotoSet_fallsBackToUserPhoto() {
        User user = User.builder()
                .id(7L)
                .email("ref@example.com")
                .photoUrl("https://lh3.googleusercontent.com/a/abc")
                .build();
        Player p = Player.builder()
                .id(1L)
                .firstName("A")
                .lastName("B")
                .position("WR")
                .user(user)
                .build();

        PlayerDTO dto = playerMapper.toDTO(p);

        assertEquals("https://lh3.googleusercontent.com/a/abc", dto.getPhotoUrl());
    }

    @Test
    void toDTO_whenNoPhotosAnywhere_photoUrlIsNull() {
        Player p = Player.builder()
                .id(1L)
                .firstName("A")
                .lastName("B")
                .position("WR")
                .build();

        PlayerDTO dto = playerMapper.toDTO(p);

        assertNull(dto.getPhotoUrl());
    }

    @Test
    @SuppressWarnings("deprecation")
    void toDTO_whenPlayerPhotoIsBlank_fallsThroughFallbackChain() {
        // Blank string must not defeat the fallback — the DB can hold "" as
        // a lingering default and we want the user avatar to surface anyway.
        User user = User.builder()
                .id(7L)
                .email("ref@example.com")
                .photoUrl("https://lh3.googleusercontent.com/a/abc")
                .build();
        Player p = Player.builder()
                .id(1L)
                .firstName("A")
                .lastName("B")
                .position("WR")
                .photoUrl("   ")
                .playerPhotoUrl("")
                .user(user)
                .build();

        PlayerDTO dto = playerMapper.toDTO(p);

        assertEquals("https://lh3.googleusercontent.com/a/abc", dto.getPhotoUrl());
    }

    @Test
    void toSummaryDTO_whenLinkedUserOnlyHasPhoto_usesUserPhoto() {
        User user = User.builder()
                .id(7L)
                .email("ref@example.com")
                .photoUrl("https://lh3.googleusercontent.com/a/abc")
                .build();
        Player p = Player.builder()
                .id(1L)
                .firstName("A")
                .lastName("B")
                .position("WR")
                .user(user)
                .build();

        PlayerSummaryDTO dto = playerMapper.toSummaryDTO(p);

        assertEquals("https://lh3.googleusercontent.com/a/abc", dto.getPhotoUrl());
    }
}
