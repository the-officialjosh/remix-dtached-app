package com.dtached.player.application.service;

import com.dtached.auth.application.service.UserService;
import com.dtached.auth.domain.entity.User;
import com.dtached.player.api.request.UpdateFootballProfileRequest;
import com.dtached.player.api.response.PlayerDTO;
import com.dtached.player.domain.entity.Player;
import com.dtached.player.infrastructure.mapper.PlayerMapper;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.shared.domain.enums.Division;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamStaff;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Pins the behaviour of {@link PlayerProfileService} — extracted from
 * {@link PlayerService} in W6 (issue #681). Mirrors the
 * updateFootballProfile and updateActiveCardTier scenarios previously
 * guarded by {@code PlayerServiceCharacterizationTest} / {@code
 * PlayerServiceUpdateActiveCardTierTest}, now asserted directly against
 * the split-out service.
 */
@ExtendWith(MockitoExtension.class)
class PlayerProfileServiceTest {

    @Mock private PlayerRepository playerRepository;
    @Mock private PlayerMapper playerMapper;
    @Mock private UserService userService;

    @InjectMocks private PlayerProfileService playerProfileService;

    @Nested
    @DisplayName("updateFootballProfile")
    class UpdateFootballProfile {

        private Team teamWithStaff(User staff) {
            Team team = Team.builder().id(9L).name("Sharks").build();
            TeamStaff ts = TeamStaff.builder().user(staff).team(team).build();
            team.setStaff(new ArrayList<>(List.of(ts)));
            return team;
        }

        @Test
        @DisplayName("Happy path — applies every non-null field, saves player")
        void happyPath_appliesFields() {
            User coach = User.builder().id(1L).email("coach@x.com").build();
            Team team = teamWithStaff(coach);
            Player p = Player.builder().id(42L).team(team).build();
            UpdateFootballProfileRequest req = UpdateFootballProfileRequest.builder()
                    .bio("new bio").position("WR").number("7")
                    .height("6'0\"").weight("180").jerseySize("L").shortsSize("M")
                    .schoolClub("ClubX").videoUrl("http://v.example/v").openToOffers("true")
                    .build();

            when(userService.findByEmail("coach@x.com")).thenReturn(coach);
            when(playerRepository.findById(42L)).thenReturn(Optional.of(p));

            playerProfileService.updateFootballProfile("coach@x.com", 42L, req);

            assertEquals("new bio", p.getBio());
            assertEquals("WR", p.getTeamPosition());
            assertEquals(7, p.getNumber());
            assertEquals("6'0\"", p.getHeight());
            assertTrue(p.getOpenToOffers());
            verify(playerRepository).save(p);
        }

        @Test
        @DisplayName("Invalid number format is silently ignored")
        void invalidNumber_silentlyIgnored() {
            User coach = User.builder().id(1L).email("coach@x.com").build();
            Team team = teamWithStaff(coach);
            Player p = Player.builder().id(42L).team(team).number(5).build();
            UpdateFootballProfileRequest req = UpdateFootballProfileRequest.builder()
                    .number("not-a-number").build();

            when(userService.findByEmail("coach@x.com")).thenReturn(coach);
            when(playerRepository.findById(42L)).thenReturn(Optional.of(p));

            playerProfileService.updateFootballProfile("coach@x.com", 42L, req);

            assertEquals(5, p.getNumber());
            verify(playerRepository).save(p);
        }

        @Test
        @DisplayName("Blank number string clears the number field")
        void blankNumber_clearsNumber() {
            User coach = User.builder().id(1L).email("coach@x.com").build();
            Team team = teamWithStaff(coach);
            Player p = Player.builder().id(42L).team(team).number(5).build();
            UpdateFootballProfileRequest req = UpdateFootballProfileRequest.builder().number("").build();

            when(userService.findByEmail("coach@x.com")).thenReturn(coach);
            when(playerRepository.findById(42L)).thenReturn(Optional.of(p));

            playerProfileService.updateFootballProfile("coach@x.com", 42L, req);

            assertNull(p.getNumber());
            verify(playerRepository).save(p);
        }

        @Test
        @DisplayName("Target not on a team — throws, nothing saved")
        void notOnTeam_throws() {
            User coach = User.builder().id(1L).email("coach@x.com").build();
            Player p = Player.builder().id(42L).team(null).build();

            when(userService.findByEmail("coach@x.com")).thenReturn(coach);
            when(playerRepository.findById(42L)).thenReturn(Optional.of(p));

            assertThrows(IllegalStateException.class,
                    () -> playerProfileService.updateFootballProfile("coach@x.com", 42L,
                            UpdateFootballProfileRequest.builder().bio("x").build()));
            verify(playerRepository, never()).save(any());
        }

        @Test
        @DisplayName("Requester not on target's team — throws 'not authorized', nothing saved")
        void notAuthorized_throws() {
            User coach = User.builder().id(1L).email("coach@x.com").build();
            User other = User.builder().id(99L).email("o@x.com").build();
            Team team = teamWithStaff(other);
            Player p = Player.builder().id(42L).team(team).build();

            when(userService.findByEmail("coach@x.com")).thenReturn(coach);
            when(playerRepository.findById(42L)).thenReturn(Optional.of(p));

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> playerProfileService.updateFootballProfile("coach@x.com", 42L,
                            UpdateFootballProfileRequest.builder().bio("x").build()));
            assertTrue(ex.getMessage().toLowerCase().contains("not authorized"));
            verify(playerRepository, never()).save(any());
        }

        @Test
        @DisplayName("Null fields — existing values preserved, save still fires")
        void nullFields_preserveExisting() {
            User coach = User.builder().id(1L).email("coach@x.com").build();
            Team team = teamWithStaff(coach);
            Player p = Player.builder().id(42L).team(team)
                    .bio("existing").height("5'10\"").build();

            when(userService.findByEmail("coach@x.com")).thenReturn(coach);
            when(playerRepository.findById(42L)).thenReturn(Optional.of(p));

            playerProfileService.updateFootballProfile("coach@x.com", 42L,
                    UpdateFootballProfileRequest.builder().build());

            assertEquals("existing", p.getBio());
            assertEquals("5'10\"", p.getHeight());
            verify(playerRepository).save(p);
        }
    }

    @Nested
    @DisplayName("updateActiveCardTier")
    class UpdateActiveCardTier {

        private Player minimal() {
            User u = User.builder().id(1L).email("p@test.com").build();
            return Player.builder().id(10L).user(u).build();
        }

        private Player completeProfile() {
            User u = User.builder().id(1L).email("p@test.com").build();
            return Player.builder().id(10L).user(u)
                    .firstName("A").lastName("B").position("QB")
                    .height("6'0\"").weight("180").city("Montreal").provinceState("QC")
                    .number(7).dob("2000-01-01").gender("M").bio("bio")
                    .preferredDivision(Division.ELITE)
                    .build();
        }

        @Test
        @DisplayName("Tier 1 always allowed")
        void tier1_alwaysAllowed() {
            Player p = minimal();
            PlayerDTO dto = PlayerDTO.builder().id(10L).activeCardTier(1).build();
            when(userService.findByEmail("p@test.com")).thenReturn(p.getUser());
            when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.of(p));
            when(playerMapper.toDTO(p)).thenReturn(dto);

            playerProfileService.updateActiveCardTier("p@test.com", 1);
            assertEquals(1, p.getActiveCardTier());
            verify(playerRepository).save(p);
        }

        @Test
        @DisplayName("Tier 2 requires complete profile — throws when incomplete")
        void tier2_incomplete_throws() {
            Player p = minimal();
            when(userService.findByEmail("p@test.com")).thenReturn(p.getUser());
            when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.of(p));

            assertThrows(IllegalStateException.class,
                    () -> playerProfileService.updateActiveCardTier("p@test.com", 2));
            verify(playerRepository, never()).save(any());
        }

        @Test
        @DisplayName("Tier 2 allowed when profile complete")
        void tier2_complete_allowed() {
            Player p = completeProfile();
            PlayerDTO dto = PlayerDTO.builder().id(10L).activeCardTier(2).build();
            when(userService.findByEmail("p@test.com")).thenReturn(p.getUser());
            when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.of(p));
            when(playerMapper.toDTO(p)).thenReturn(dto);

            playerProfileService.updateActiveCardTier("p@test.com", 2);
            assertEquals(2, p.getActiveCardTier());
            verify(playerRepository).save(p);
        }

        @Test
        @DisplayName("Tier 3 requires team — throws without one")
        void tier3_noTeam_throws() {
            Player p = minimal();
            when(userService.findByEmail("p@test.com")).thenReturn(p.getUser());
            when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.of(p));

            assertThrows(IllegalStateException.class,
                    () -> playerProfileService.updateActiveCardTier("p@test.com", 3));
            verify(playerRepository, never()).save(any());
        }

        @Test
        @DisplayName("Tier 4 requires maxUnlockedCardTier>=4")
        void tier4_lowUnlock_throws() {
            Player p = minimal();
            p.setMaxUnlockedCardTier(3);
            when(userService.findByEmail("p@test.com")).thenReturn(p.getUser());
            when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.of(p));

            assertThrows(IllegalStateException.class,
                    () -> playerProfileService.updateActiveCardTier("p@test.com", 4));
            verify(playerRepository, never()).save(any());
        }

        @Test
        @DisplayName("Tier 0 or 5 or null rejected with IllegalArgumentException")
        void invalidTier_rejected() {
            assertThrows(IllegalArgumentException.class,
                    () -> playerProfileService.updateActiveCardTier("p@test.com", 0));
            assertThrows(IllegalArgumentException.class,
                    () -> playerProfileService.updateActiveCardTier("p@test.com", 5));
            assertThrows(IllegalArgumentException.class,
                    () -> playerProfileService.updateActiveCardTier("p@test.com", null));
            verifyNoInteractions(playerRepository);
        }

        @Test
        @DisplayName("No player profile — throws")
        void noProfile_throws() {
            User u = User.builder().id(1L).email("p@test.com").build();
            when(userService.findByEmail("p@test.com")).thenReturn(u);
            when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.empty());

            assertThrows(RuntimeException.class,
                    () -> playerProfileService.updateActiveCardTier("p@test.com", 1));
        }
    }
}
