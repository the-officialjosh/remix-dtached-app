package com.dtached.player.application.service;

import com.dtached.shared.domain.enums.Division;
import com.dtached.audit.domain.entity.ReleaseRecord;
import com.dtached.audit.domain.entity.RosterMovement;
import com.dtached.audit.infrastructure.repository.ReleaseRecordRepository;
import com.dtached.audit.infrastructure.repository.RosterMovementRepository;
import com.dtached.auth.application.service.UserService;
import com.dtached.auth.domain.entity.User;
import com.dtached.notification.port.NotificationPort;
import com.dtached.player.api.response.PlayerSummaryDTO;
import com.dtached.player.domain.entity.Player;
import com.dtached.player.infrastructure.mapper.PlayerMapper;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamStaff;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Pins the behaviour of {@link PlayerFreeAgentService} — extracted from
 * {@link PlayerService} in W6 (issue #681). Mirrors the free-agent-market,
 * visibility-toggle, and release flows previously guarded by
 * {@code PlayerServiceCharacterizationTest}, now asserted directly against
 * the split-out service.
 */
@ExtendWith(MockitoExtension.class)
class PlayerFreeAgentServiceTest {

    @Mock private PlayerRepository playerRepository;
    @Mock private ReleaseRecordRepository releaseRecordRepository;
    @Mock private RosterMovementRepository rosterMovementRepository;
    @Mock private NotificationPort notificationPort;
    @Mock private PlayerMapper playerMapper;
    @Mock private UserService userService;

    @InjectMocks private PlayerFreeAgentService playerFreeAgentService;

    @Test
    void includingUnverifiedPlayersStillRespectsOfferPreferencesVisibilityAndDivision() {
        Player eligible = Player.builder().id(1L).freeAgentVisible(true).openToOffers(true)
                .preferredDivision(Division.U18).isVerified(false).build();
        Player hidden = Player.builder().id(2L).freeAgentVisible(false).openToOffers(true)
                .preferredDivision(Division.U18).build();
        Player other = Player.builder().id(3L).freeAgentVisible(true).openToOffers(true)
                .preferredDivision(Division.U16).build();
        Player optedOut = Player.builder().id(4L).freeAgentVisible(true).openToOffers(false)
                .preferredDivision(Division.U18).build();
        when(playerRepository.findByStatus("FREE_AGENT")).thenReturn(List.of(eligible, hidden, other, optedOut));

        playerFreeAgentService.getRecruitableFreeAgents(null, true, Division.U18);
        verify(playerMapper).toSummaryDTOList(List.of(eligible));
    }

    @Nested
    @DisplayName("getFreeAgents")
    class GetFreeAgents {

        @Test
        @DisplayName("includeUnverified=true, position=null — returns all FREE_AGENT")
        void includeUnverified_noPosition() {
            Player p = Player.builder().id(1L).status("FREE_AGENT").isVerified(false)
                    .freeAgentVisible(true).team(null).build();
            when(playerRepository.findByStatus("FREE_AGENT")).thenReturn(List.of(p));
            when(playerMapper.toSummaryDTOList(List.of(p)))
                    .thenReturn(List.of(PlayerSummaryDTO.builder().id(1L).build()));

            List<PlayerSummaryDTO> result = playerFreeAgentService.getFreeAgents(null, true);
            assertEquals(1, result.size());
        }

        @Test
        @DisplayName("includeUnverified=true, position=qb — uppercases before lookup")
        void includeUnverified_byPosition() {
            Player p = Player.builder().id(1L).status("FREE_AGENT").position("QB").isVerified(false)
                    .freeAgentVisible(true).team(null).build();
            when(playerRepository.findByStatusAndPosition("FREE_AGENT", "QB")).thenReturn(List.of(p));
            when(playerMapper.toSummaryDTOList(List.of(p)))
                    .thenReturn(List.of(PlayerSummaryDTO.builder().id(1L).build()));

            playerFreeAgentService.getFreeAgents("qb", true);
            verify(playerRepository).findByStatusAndPosition("FREE_AGENT", "QB");
        }

        @Test
        @DisplayName("includeUnverified=false — uses verified+openToOffers+visible overload")
        void verifiedPath_usesFullyQualifiedQuery() {
            when(playerRepository.findByStatusAndIsVerifiedAndOpenToOffersAndFreeAgentVisible(
                    "FREE_AGENT", true, true, true)).thenReturn(List.of());
            when(playerMapper.toSummaryDTOList(List.of())).thenReturn(List.of());

            playerFreeAgentService.getFreeAgents("   ", false);
            verify(playerRepository).findByStatusAndIsVerifiedAndOpenToOffersAndFreeAgentVisible(
                    "FREE_AGENT", true, true, true);
            verify(playerRepository, never())
                    .findByStatusAndIsVerifiedAndOpenToOffersAndFreeAgentVisibleAndPosition(
                            anyString(), any(), any(), any(), anyString());
        }

        @Test
        @DisplayName("post-filter drops players with freeAgentVisible=false")
        void postFilter_dropsHidden() {
            Player visible = Player.builder().id(1L).status("FREE_AGENT").isVerified(true)
                    .openToOffers(true).freeAgentVisible(true).team(null).build();
            Player hidden = Player.builder().id(2L).status("FREE_AGENT").isVerified(true)
                    .openToOffers(true).freeAgentVisible(false).team(null).build();
            when(playerRepository.findByStatusAndIsVerifiedAndOpenToOffersAndFreeAgentVisible(
                    "FREE_AGENT", true, true, true))
                    .thenReturn(List.of(visible, hidden));
            when(playerMapper.toSummaryDTOList(List.of(visible)))
                    .thenReturn(List.of(PlayerSummaryDTO.builder().id(1L).build()));

            List<PlayerSummaryDTO> result = playerFreeAgentService.getFreeAgents(null, false);
            assertEquals(1, result.size());
            verify(playerMapper).toSummaryDTOList(List.of(visible));
        }

        @Test
        @DisplayName("post-filter drops players already on a team")
        void postFilter_dropsOnTeam() {
            Team team = Team.builder().id(9L).name("X").build();
            Player free = Player.builder().id(1L).status("FREE_AGENT").isVerified(true)
                    .openToOffers(true).freeAgentVisible(true).team(null).build();
            Player onTeam = Player.builder().id(2L).status("FREE_AGENT").isVerified(true)
                    .openToOffers(true).freeAgentVisible(true).team(team).build();
            when(playerRepository.findByStatusAndIsVerifiedAndOpenToOffersAndFreeAgentVisible(
                    "FREE_AGENT", true, true, true)).thenReturn(List.of(free, onTeam));
            when(playerMapper.toSummaryDTOList(List.of(free)))
                    .thenReturn(List.of(PlayerSummaryDTO.builder().id(1L).build()));

            List<PlayerSummaryDTO> result = playerFreeAgentService.getFreeAgents(null, false);
            assertEquals(1, result.size());
            verify(playerMapper).toSummaryDTOList(List.of(free));
        }
    }

    @Nested
    @DisplayName("toggleFreeAgentVisibility")
    class ToggleFreeAgentVisibility {

        @Test
        @DisplayName("flips true to false")
        void fromTrueToFalse() {
            User user = User.builder().id(1L).email("p@test.com").build();
            Player player = Player.builder().id(1L).user(user).isVerified(true).openToOffers(true).build();
            when(userService.findByEmail("p@test.com")).thenReturn(user);
            when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.of(player));
            when(playerRepository.save(any(Player.class))).thenReturn(player);

            boolean result = playerFreeAgentService.toggleFreeAgentVisibility("p@test.com");
            assertFalse(result);
            assertFalse(player.getOpenToOffers());
        }

        @Test
        @DisplayName("unverified player — throws, no save")
        void unverified_throws() {
            User user = User.builder().id(1L).email("p@test.com").build();
            Player player = Player.builder().id(1L).user(user).isVerified(false).build();
            when(userService.findByEmail("p@test.com")).thenReturn(user);
            when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.of(player));

            assertThrows(IllegalStateException.class,
                    () -> playerFreeAgentService.toggleFreeAgentVisibility("p@test.com"));
            verify(playerRepository, never()).save(any());
        }

        @Test
        @DisplayName("on a team — throws, no save")
        void onTeam_throws() {
            User user = User.builder().id(1L).email("p@test.com").build();
            Team team = Team.builder().id(9L).build();
            Player player = Player.builder().id(1L).user(user).isVerified(true).team(team).build();
            when(userService.findByEmail("p@test.com")).thenReturn(user);
            when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.of(player));

            assertThrows(IllegalStateException.class,
                    () -> playerFreeAgentService.toggleFreeAgentVisibility("p@test.com"));
            verify(playerRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("setFreeAgentVisibility")
    class SetFreeAgentVisibility {

        @Test
        @DisplayName("true writes freeAgentVisible=true, returns true")
        void setTrue() {
            User user = User.builder().id(1L).email("p@test.com").build();
            Player player = Player.builder().id(1L).user(user).freeAgentVisible(false).build();
            when(userService.findByEmail("p@test.com")).thenReturn(user);
            when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.of(player));
            when(playerRepository.save(any(Player.class))).thenReturn(player);

            boolean result = playerFreeAgentService.setFreeAgentVisibility("p@test.com", true);
            assertTrue(result);
            assertTrue(player.getFreeAgentVisible());
        }

        @Test
        @DisplayName("false writes freeAgentVisible=false, returns false")
        void setFalse() {
            User user = User.builder().id(1L).email("p@test.com").build();
            Player player = Player.builder().id(1L).user(user).freeAgentVisible(true).build();
            when(userService.findByEmail("p@test.com")).thenReturn(user);
            when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.of(player));
            when(playerRepository.save(any(Player.class))).thenReturn(player);

            boolean result = playerFreeAgentService.setFreeAgentVisibility("p@test.com", false);
            assertFalse(result);
            assertFalse(player.getFreeAgentVisible());
        }

        @Test
        @DisplayName("no player profile — throws RuntimeException")
        void missingProfile_throws() {
            User user = User.builder().id(1L).email("p@test.com").build();
            when(userService.findByEmail("p@test.com")).thenReturn(user);
            when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.empty());

            assertThrows(RuntimeException.class,
                    () -> playerFreeAgentService.setFreeAgentVisibility("p@test.com", true));
        }
    }

    @Nested
    @DisplayName("releasePlayer")
    class ReleasePlayerNested {

        private User staff(Long id, String email) {
            return User.builder().id(id).email(email).firstName("Coach").lastName("X").build();
        }

        private Player playerOnTeamWithStaff(Long playerId, User staffUser, Long teamId) {
            Team team = Team.builder().id(teamId).name("Sharks").build();
            TeamStaff ts = TeamStaff.builder().user(staffUser).team(team).build();
            team.setStaff(new ArrayList<>(List.of(ts)));

            return Player.builder()
                    .id(playerId)
                    .firstName("A").lastName("B")
                    .team(team)
                    .user(User.builder().id(555L).email("player@x.com").build())
                    .openToOffers(true)
                    .freeAgentVisible(true)
                    .build();
        }

        @Test
        @DisplayName("Happy path — writes ReleaseRecord + RosterMovement, notifies, resets state")
        void happyPath() {
            User coach = staff(1L, "coach@x.com");
            Player target = playerOnTeamWithStaff(42L, coach, 9L);
            when(userService.findByEmail("coach@x.com")).thenReturn(coach);
            when(playerRepository.findById(42L)).thenReturn(Optional.of(target));

            playerFreeAgentService.releasePlayer("coach@x.com", 42L);

            assertNull(target.getTeam());
            assertEquals("FREE_AGENT", target.getStatus());

            ArgumentCaptor<ReleaseRecord> rrCaptor = ArgumentCaptor.forClass(ReleaseRecord.class);
            verify(releaseRecordRepository).save(rrCaptor.capture());
            ReleaseRecord rr = rrCaptor.getValue();
            assertEquals(42L, rr.getPlayerId());
            assertEquals(9L, rr.getTeamId());
            assertEquals("Sharks", rr.getTeamName());
            assertEquals("COACH_RELEASE", rr.getReason());

            ArgumentCaptor<RosterMovement> rmCaptor = ArgumentCaptor.forClass(RosterMovement.class);
            verify(rosterMovementRepository).save(rmCaptor.capture());
            RosterMovement rm = rmCaptor.getValue();
            assertEquals("RELEASE", rm.getMovementType());
            assertEquals("COACH_RELEASE", rm.getSource());

            verify(notificationPort).send(
                    eq(555L), eq("TEAM_LEAVE"),
                    contains("released from Sharks"),
                    anyString(), any());
            verify(playerRepository).save(target);
        }

        @Test
        @DisplayName("Not on any team — throws, nothing persisted")
        void notOnTeam_throws() {
            User coach = staff(1L, "coach@x.com");
            Player target = Player.builder().id(42L).team(null).firstName("A").lastName("B").build();
            when(userService.findByEmail("coach@x.com")).thenReturn(coach);
            when(playerRepository.findById(42L)).thenReturn(Optional.of(target));

            assertThrows(IllegalStateException.class,
                    () -> playerFreeAgentService.releasePlayer("coach@x.com", 42L));
            verify(releaseRecordRepository, never()).save(any());
            verify(rosterMovementRepository, never()).save(any());
            verifyNoInteractions(notificationPort);
        }

        @Test
        @DisplayName("Staff not on target's team — throws, nothing persisted")
        void notAuthorized_throws() {
            User realStaff = staff(1L, "coach@x.com");
            User otherStaff = staff(99L, "someone@x.com");
            Player target = playerOnTeamWithStaff(42L, otherStaff, 9L);
            when(userService.findByEmail("coach@x.com")).thenReturn(realStaff);
            when(playerRepository.findById(42L)).thenReturn(Optional.of(target));

            assertThrows(IllegalStateException.class,
                    () -> playerFreeAgentService.releasePlayer("coach@x.com", 42L));
            verify(releaseRecordRepository, never()).save(any());
            verify(rosterMovementRepository, never()).save(any());
            verifyNoInteractions(notificationPort);
        }
    }
}
