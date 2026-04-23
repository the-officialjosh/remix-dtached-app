package com.dtached.player.application.service;

import com.dtached.audit.domain.entity.ReleaseRecord;
import com.dtached.audit.domain.entity.RosterMovement;
import com.dtached.audit.infrastructure.repository.ReleaseRecordRepository;
import com.dtached.audit.infrastructure.repository.RosterMovementRepository;
import com.dtached.auth.application.service.UserService;
import com.dtached.auth.domain.entity.User;
import com.dtached.notification.port.NotificationPort;
import com.dtached.player.api.request.UpdateFootballProfileRequest;
import com.dtached.player.api.response.PlayerDTO;
import com.dtached.player.api.response.PlayerSummaryDTO;
import com.dtached.player.domain.entity.Player;
import com.dtached.player.domain.entity.PlayerDivisionAssignment;
import com.dtached.player.infrastructure.mapper.PlayerMapper;
import com.dtached.player.infrastructure.repository.PlayerDivisionAssignmentRepository;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.registration.api.request.PlayerRegistrationRequest;
import com.dtached.shared.domain.enums.DivisionAssignmentStatus;
import com.dtached.shared.domain.enums.Division;
import com.dtached.team.application.service.TeamService;
import com.dtached.team.api.response.TeamDTO;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamDivision;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.team.infrastructure.repository.TeamRepository;
import com.dtached.team.infrastructure.repository.TeamRequestRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Characterization tests for {@link PlayerService} — W0 safety net ahead of
 * W6 (PlayerService split). See issue #673 / #656.
 *
 * <p>Fills coverage gaps in {@link PlayerServiceTest}:
 *
 * <ul>
 *   <li>{@code registerPlayer} — auto-tag generation, duplicate rejection,
 *       status-defaulting, builder field propagation.</li>
 *   <li>{@code getMyPlayer} — division-name enrichment from the active
 *       assignment list.</li>
 *   <li>{@code getMyTeam} — null-team short circuit and division-scoped
 *       roster filtering.</li>
 *   <li>{@code getPlayerByTag} — tag normalisation (trim + uppercase).</li>
 *   <li>{@code getFreeAgents} — both includeUnverified branches, by-position
 *       branches, and the post-filter that drops hidden / on-team players.</li>
 *   <li>{@code verifyPlayer(email, playerId)} — admin (playerId != null) and
 *       self (playerId == null) branches.</li>
 *   <li>{@code setFreeAgentVisibility} — both true and false paths.</li>
 *   <li>{@code releasePlayer} — happy path (release record + roster movement
 *       + notification), not-on-team, not-authorized.</li>
 *   <li>{@code updateFootballProfile} — auth check, partial updates, invalid
 *       jersey number handled silently, blank-string number clears.</li>
 *   <li>{@code updateActiveCardTier} — each tier gate (1 / 2 / 3 / 4) and
 *       invalid ranges.</li>
 *   <li>{@code countByStatus} — delegate test matching the other dashboard
 *       hooks.</li>
 * </ul>
 *
 * <p>The findFirstByUserId() call is exercised in every flow that starts
 * from an email — pinning those paths doubles as a behaviour guard against
 * an accidental switch to findByUserId (the list-returning variant) during
 * the W6 split.
 */
@ExtendWith(MockitoExtension.class)
class PlayerServiceCharacterizationTest {

    @Mock private PlayerRepository playerRepository;
    @Mock private ReleaseRecordRepository releaseRecordRepository;
    @Mock private RosterMovementRepository rosterMovementRepository;
    @Mock private NotificationPort notificationPort;
    @Mock private PlayerMapper playerMapper;
    @Mock private UserService userService;
    @Mock private TeamRepository teamRepository;
    @Mock private TeamRequestRepository teamRequestRepository;
    @Mock private TeamService teamService;
    @Mock private PlayerDivisionAssignmentRepository playerDivisionAssignmentRepository;

    // Collaborators split out in W6 (issue #681) — constructed against the same
    // mocked repositories so the facade continues to exercise the real
    // persistence / lookup calls the characterization tests guard against.
    private PlayerVerificationService playerVerificationService;
    private PlayerFreeAgentService playerFreeAgentService;
    private PlayerProfileService playerProfileService;
    private PlayerService playerService;

    @BeforeEach
    void setUpFacade() {
        playerVerificationService = new PlayerVerificationService(playerRepository, userService);
        playerFreeAgentService = new PlayerFreeAgentService(
                playerRepository,
                releaseRecordRepository,
                rosterMovementRepository,
                notificationPort,
                playerMapper,
                userService
        );
        playerProfileService = new PlayerProfileService(playerRepository, playerMapper, userService);
        playerService = new PlayerService(
                playerRepository,
                releaseRecordRepository,
                rosterMovementRepository,
                notificationPort,
                playerMapper,
                userService,
                teamRepository,
                teamRequestRepository,
                teamService,
                playerDivisionAssignmentRepository,
                playerVerificationService,
                playerFreeAgentService,
                playerProfileService
        );
    }

    // ───────────────────────── registerPlayer() ─────────────────────────

    @Nested
    @DisplayName("registerPlayer")
    class RegisterPlayer {

        @Test
        @DisplayName("Happy path — persists player with trimmed names, auto-generated playerTag, default status FREE_AGENT")
        void happyPath_persistsWithTrimmedNamesAndAutoTag() {
            User user = User.builder().id(1L).email("p@test.com").build();
            PlayerRegistrationRequest req = PlayerRegistrationRequest.builder()
                    .firstName("  Josh  ")
                    .lastName("  Ohl  ")
                    .dob("1999-01-01")
                    .gender("M")
                    .position("QB")
                    .city("Montreal")
                    .province("QC")
                    .bio("bio")
                    .jerseyNumber(7)
                    .preferredDivision(Division.ELITE)
                    .build();
            Player saved = Player.builder().id(10L).firstName("Josh").lastName("Ohl").build();
            PlayerDTO dto = PlayerDTO.builder().id(10L).firstName("Josh").build();

            when(userService.findByEmail("p@test.com")).thenReturn(user);
            when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.empty());
            when(playerRepository.save(any(Player.class))).thenReturn(saved);
            when(playerMapper.toDTO(saved)).thenReturn(dto);

            PlayerDTO result = playerService.registerPlayer("p@test.com", req);

            assertEquals("Josh", result.getFirstName());
            ArgumentCaptor<Player> captor = ArgumentCaptor.forClass(Player.class);
            verify(playerRepository).save(captor.capture());
            Player persisted = captor.getValue();
            assertEquals("Josh", persisted.getFirstName(), "first name must be trimmed");
            assertEquals("Ohl", persisted.getLastName(), "last name must be trimmed");
            assertEquals("FREE_AGENT", persisted.getStatus(),
                    "status defaults to FREE_AGENT on fresh registration");
            assertNotNull(persisted.getPlayerTag(), "a player tag must be auto-generated");
            assertFalse(persisted.getPlayerTag().isBlank(), "player tag must be non-blank");
            assertEquals(user, persisted.getUser());
        }

        @Test
        @DisplayName("Existing player profile for user — throws IllegalStateException, does not save")
        void duplicateProfile_throwsAndSkipsSave() {
            User user = User.builder().id(1L).email("p@test.com").build();
            Player existing = Player.builder().id(9L).user(user).build();

            when(userService.findByEmail("p@test.com")).thenReturn(user);
            when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.of(existing));

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> playerService.registerPlayer("p@test.com",
                            PlayerRegistrationRequest.builder()
                                    .firstName("A").lastName("B")
                                    .dob("2000-01-01").gender("M").position("QB")
                                    .build()));
            assertTrue(ex.getMessage().toLowerCase().contains("already"),
                    "error must mention 'already'");
            verify(playerRepository, never()).save(any());
        }
    }

    // ───────────────────────── getMyPlayer() division enrichment ─────────────────────────

    @Test
    @DisplayName("getMyPlayer — active-division assignment enriches divisionName on the returned DTO")
    void getMyPlayer_enrichesDivisionName() {
        User user = User.builder().id(1L).email("p@test.com").build();
        Player player = Player.builder().id(10L).user(user).firstName("A").lastName("B").build();
        PlayerDTO dto = PlayerDTO.builder().id(10L).firstName("A").build();

        Team team = Team.builder().id(1L).name("T").build();
        TeamDivision division = TeamDivision.builder().team(team).name("U16").build();
        PlayerDivisionAssignment active = PlayerDivisionAssignment.builder()
                .player(player).division(division).status(DivisionAssignmentStatus.ACTIVE).build();

        when(userService.findByEmail("p@test.com")).thenReturn(user);
        when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.of(player));
        when(playerMapper.toDTO(player)).thenReturn(dto);
        when(playerDivisionAssignmentRepository.findByPlayerIdAndStatus(
                10L, DivisionAssignmentStatus.ACTIVE))
                .thenReturn(List.of(active));

        PlayerDTO result = playerService.getMyPlayer("p@test.com");

        assertEquals("U16", result.getDivisionName(),
                "divisionName must be populated from the first active assignment");
    }

    @Test
    @DisplayName("getMyPlayer — no active division assignment leaves divisionName null")
    void getMyPlayer_noActiveDivision_leavesDivisionNameNull() {
        User user = User.builder().id(1L).email("p@test.com").build();
        Player player = Player.builder().id(10L).user(user).build();
        PlayerDTO dto = PlayerDTO.builder().id(10L).build();

        when(userService.findByEmail("p@test.com")).thenReturn(user);
        when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.of(player));
        when(playerMapper.toDTO(player)).thenReturn(dto);
        when(playerDivisionAssignmentRepository.findByPlayerIdAndStatus(
                10L, DivisionAssignmentStatus.ACTIVE))
                .thenReturn(List.of());

        PlayerDTO result = playerService.getMyPlayer("p@test.com");

        assertNull(result.getDivisionName());
    }

    // ───────────────────────── getMyTeam() ─────────────────────────

    @Test
    @DisplayName("getMyTeam — player without a team returns null")
    void getMyTeam_nullTeam_returnsNull() {
        User user = User.builder().id(1L).email("p@test.com").build();
        Player player = Player.builder().id(10L).user(user).team(null).build();

        when(userService.findByEmail("p@test.com")).thenReturn(user);
        when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.of(player));

        assertNull(playerService.getMyTeam("p@test.com"));
        verifyNoInteractions(teamService);
    }

    @Test
    @DisplayName("getMyTeam — roster is filtered to only include players in the same division(s) as the requester")
    void getMyTeam_filtersRosterByRequesterDivisions() {
        User user = User.builder().id(1L).email("p@test.com").build();
        Team team = Team.builder().id(2L).name("Sharks").build();
        Player me = Player.builder().id(10L).user(user).team(team).build();

        TeamDivision div = TeamDivision.builder().team(team).name("U16").build();
        PlayerDivisionAssignment myAssign = PlayerDivisionAssignment.builder()
                .player(me).division(div).status(DivisionAssignmentStatus.ACTIVE).build();

        // Two teammates — one in U16 (should remain), one in U18 (should be dropped).
        PlayerDTO teammateU16 = PlayerDTO.builder().id(11L).divisionName("U16").build();
        PlayerDTO teammateU18 = PlayerDTO.builder().id(12L).divisionName("U18").build();
        TeamDTO rosterDto = TeamDTO.builder().id(2L).name("Sharks")
                .roster(new ArrayList<>(List.of(teammateU16, teammateU18))).build();

        when(userService.findByEmail("p@test.com")).thenReturn(user);
        when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.of(me));
        when(teamService.getTeamWithRoster(team)).thenReturn(rosterDto);
        when(playerDivisionAssignmentRepository.findByPlayerIdAndStatus(
                10L, DivisionAssignmentStatus.ACTIVE))
                .thenReturn(List.of(myAssign));

        TeamDTO result = playerService.getMyTeam("p@test.com");

        assertEquals(1, result.getRoster().size(),
                "roster must be filtered to only the requester's division");
        assertEquals(11L, result.getRoster().get(0).getId());
    }

    @Test
    @DisplayName("getMyTeam — no active division leaves roster untouched")
    void getMyTeam_noAssignmentLeavesRosterUntouched() {
        User user = User.builder().id(1L).email("p@test.com").build();
        Team team = Team.builder().id(2L).name("Sharks").build();
        Player me = Player.builder().id(10L).user(user).team(team).build();

        PlayerDTO a = PlayerDTO.builder().id(11L).divisionName("U16").build();
        PlayerDTO b = PlayerDTO.builder().id(12L).divisionName("U18").build();
        TeamDTO rosterDto = TeamDTO.builder().id(2L).name("Sharks")
                .roster(new ArrayList<>(List.of(a, b))).build();

        when(userService.findByEmail("p@test.com")).thenReturn(user);
        when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.of(me));
        when(teamService.getTeamWithRoster(team)).thenReturn(rosterDto);
        when(playerDivisionAssignmentRepository.findByPlayerIdAndStatus(
                10L, DivisionAssignmentStatus.ACTIVE))
                .thenReturn(List.of());

        TeamDTO result = playerService.getMyTeam("p@test.com");

        assertEquals(2, result.getRoster().size(),
                "no active division: roster must NOT be filtered");
    }

    // ───────────────────────── getPlayerByTag() ─────────────────────────

    @Test
    @DisplayName("getPlayerByTag — tag is trimmed and upper-cased before lookup")
    void getPlayerByTag_normalizesInput() {
        Player player = Player.builder().id(10L).playerTag("ABC-123").build();
        PlayerDTO dto = PlayerDTO.builder().id(10L).playerTag("ABC-123").build();

        when(playerRepository.findByPlayerTag("ABC-123")).thenReturn(Optional.of(player));
        when(playerMapper.toDTO(player)).thenReturn(dto);

        PlayerDTO result = playerService.getPlayerByTag("  abc-123  ");

        assertEquals("ABC-123", result.getPlayerTag());
        verify(playerRepository).findByPlayerTag("ABC-123");
    }

    @Test
    @DisplayName("getPlayerByTag — unknown tag throws RuntimeException")
    void getPlayerByTag_missing_throws() {
        when(playerRepository.findByPlayerTag("NOPE")).thenReturn(Optional.empty());

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> playerService.getPlayerByTag("nope"));
        // The facade echoes the CALLER-supplied tag in the error message (not
        // the normalised upper-case form). Pin this so the message remains
        // human-readable with the original casing the user typed.
        assertTrue(ex.getMessage().contains("nope"),
                "error message includes the caller-supplied tag");
    }

    // ───────────────────────── getFreeAgents() expanded paths ─────────────────────────

    @Test
    @DisplayName("getFreeAgents(includeUnverified=true, position=null) — returns all FREE_AGENT (incl. unverified)")
    void getFreeAgents_includeUnverified_noPosition() {
        Player p = Player.builder().id(1L).status("FREE_AGENT").isVerified(false)
                .freeAgentVisible(true).team(null).build();
        PlayerSummaryDTO summary = PlayerSummaryDTO.builder().id(1L).build();

        when(playerRepository.findByStatus("FREE_AGENT")).thenReturn(List.of(p));
        when(playerMapper.toSummaryDTOList(List.of(p))).thenReturn(List.of(summary));

        List<PlayerSummaryDTO> result = playerService.getFreeAgents(null, true);

        assertEquals(1, result.size());
    }

    @Test
    @DisplayName("getFreeAgents(includeUnverified=true, position=QB) — uppercases position before lookup")
    void getFreeAgents_includeUnverified_byPosition() {
        Player p = Player.builder().id(1L).status("FREE_AGENT").position("QB").isVerified(false)
                .freeAgentVisible(true).team(null).build();

        when(playerRepository.findByStatusAndPosition("FREE_AGENT", "QB")).thenReturn(List.of(p));
        when(playerMapper.toSummaryDTOList(List.of(p))).thenReturn(
                List.of(PlayerSummaryDTO.builder().id(1L).build()));

        playerService.getFreeAgents("qb", true);

        verify(playerRepository).findByStatusAndPosition("FREE_AGENT", "QB");
    }

    @Test
    @DisplayName("getFreeAgents — post-filter drops players with freeAgentVisible=false")
    void getFreeAgents_postFilter_dropsHiddenPlayers() {
        Player visible = Player.builder().id(1L).status("FREE_AGENT").isVerified(true)
                .openToOffers(true).freeAgentVisible(true).team(null).build();
        Player hidden = Player.builder().id(2L).status("FREE_AGENT").isVerified(true)
                .openToOffers(true).freeAgentVisible(false).team(null).build();

        when(playerRepository.findByStatusAndIsVerifiedAndOpenToOffersAndFreeAgentVisible(
                "FREE_AGENT", true, true, true))
                .thenReturn(List.of(visible, hidden));
        when(playerMapper.toSummaryDTOList(List.of(visible)))
                .thenReturn(List.of(PlayerSummaryDTO.builder().id(1L).build()));

        List<PlayerSummaryDTO> result = playerService.getFreeAgents(null, false);

        // Only the visible one survives the post-filter
        assertEquals(1, result.size());
        verify(playerMapper).toSummaryDTOList(List.of(visible));
    }

    @Test
    @DisplayName("getFreeAgents — post-filter drops players already on a team")
    void getFreeAgents_postFilter_dropsPlayersOnTeam() {
        Team team = Team.builder().id(9L).name("X").build();
        Player free = Player.builder().id(1L).status("FREE_AGENT").isVerified(true)
                .openToOffers(true).freeAgentVisible(true).team(null).build();
        Player onTeam = Player.builder().id(2L).status("FREE_AGENT").isVerified(true)
                .openToOffers(true).freeAgentVisible(true).team(team).build();

        when(playerRepository.findByStatusAndIsVerifiedAndOpenToOffersAndFreeAgentVisible(
                "FREE_AGENT", true, true, true))
                .thenReturn(List.of(free, onTeam));
        when(playerMapper.toSummaryDTOList(List.of(free)))
                .thenReturn(List.of(PlayerSummaryDTO.builder().id(1L).build()));

        List<PlayerSummaryDTO> result = playerService.getFreeAgents(null, false);

        assertEquals(1, result.size());
        verify(playerMapper).toSummaryDTOList(List.of(free));
    }

    @Test
    @DisplayName("getFreeAgents(includeUnverified=false, blank position) — uses no-position overload")
    void getFreeAgents_blankPosition_usesUnfilteredOverload() {
        when(playerRepository.findByStatusAndIsVerifiedAndOpenToOffersAndFreeAgentVisible(
                "FREE_AGENT", true, true, true)).thenReturn(List.of());
        when(playerMapper.toSummaryDTOList(List.of())).thenReturn(List.of());

        playerService.getFreeAgents("   ", false);

        verify(playerRepository).findByStatusAndIsVerifiedAndOpenToOffersAndFreeAgentVisible(
                "FREE_AGENT", true, true, true);
        verify(playerRepository, never())
                .findByStatusAndIsVerifiedAndOpenToOffersAndFreeAgentVisibleAndPosition(
                        anyString(), any(), any(), any(), anyString());
    }

    // ───────────────────────── verifyPlayer(email, playerId) ─────────────────────────

    @Test
    @DisplayName("verifyPlayer(email, playerId!=null) — admin path: loads by id, sets verified")
    void verifyPlayer_adminPath_loadsById() {
        User admin = User.builder().id(999L).email("admin@x.com").build();
        Player target = Player.builder().id(42L).isVerified(false).build();

        when(userService.findByEmail("admin@x.com")).thenReturn(admin);
        when(playerRepository.findById(42L)).thenReturn(Optional.of(target));

        playerService.verifyPlayer("admin@x.com", 42L);

        assertTrue(target.getIsVerified());
        verify(playerRepository).save(target);
        verify(playerRepository, never()).findFirstByUserId(anyLong());
    }

    @Test
    @DisplayName("verifyPlayer(email, null) — self-verification: loads by userId, sets verified")
    void verifyPlayer_selfPath_loadsByUserId() {
        User user = User.builder().id(1L).email("p@test.com").build();
        Player me = Player.builder().id(10L).user(user).isVerified(false).build();

        when(userService.findByEmail("p@test.com")).thenReturn(user);
        when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.of(me));

        playerService.verifyPlayer("p@test.com", null);

        assertTrue(me.getIsVerified());
        verify(playerRepository).save(me);
        verify(playerRepository, never()).findById(anyLong());
    }

    @Test
    @DisplayName("verifyPlayer(email, nonexistent id) — throws RuntimeException, no save")
    void verifyPlayer_missingAdminTarget_throws() {
        User admin = User.builder().id(999L).email("admin@x.com").build();
        when(userService.findByEmail("admin@x.com")).thenReturn(admin);
        when(playerRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(RuntimeException.class,
                () -> playerService.verifyPlayer("admin@x.com", 999L));
        verify(playerRepository, never()).save(any());
    }

    // ───────────────────────── toggleFreeAgentVisibility additional ─────────────────────────

    @Test
    @DisplayName("toggleFreeAgentVisibility — flips true to false")
    void toggleFreeAgentVisibility_fromTrueToFalse() {
        User user = User.builder().id(1L).email("p@test.com").build();
        Player player = Player.builder().id(1L).user(user).isVerified(true)
                .openToOffers(true).build();

        when(userService.findByEmail("p@test.com")).thenReturn(user);
        when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.of(player));
        when(playerRepository.save(any(Player.class))).thenReturn(player);

        boolean result = playerService.toggleFreeAgentVisibility("p@test.com");

        assertFalse(result);
        assertFalse(player.getOpenToOffers());
    }

    // ───────────────────────── setFreeAgentVisibility ─────────────────────────

    @Test
    @DisplayName("setFreeAgentVisibility(true) — writes freeAgentVisible=true, returns true")
    void setFreeAgentVisibility_true() {
        User user = User.builder().id(1L).email("p@test.com").build();
        Player player = Player.builder().id(1L).user(user).freeAgentVisible(false).build();

        when(userService.findByEmail("p@test.com")).thenReturn(user);
        when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.of(player));
        when(playerRepository.save(any(Player.class))).thenReturn(player);

        boolean result = playerService.setFreeAgentVisibility("p@test.com", true);

        assertTrue(result);
        assertTrue(player.getFreeAgentVisible());
        verify(playerRepository).save(player);
    }

    @Test
    @DisplayName("setFreeAgentVisibility(false) — writes freeAgentVisible=false, returns false")
    void setFreeAgentVisibility_false() {
        User user = User.builder().id(1L).email("p@test.com").build();
        Player player = Player.builder().id(1L).user(user).freeAgentVisible(true).build();

        when(userService.findByEmail("p@test.com")).thenReturn(user);
        when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.of(player));
        when(playerRepository.save(any(Player.class))).thenReturn(player);

        boolean result = playerService.setFreeAgentVisibility("p@test.com", false);

        assertFalse(result);
        assertFalse(player.getFreeAgentVisible());
        verify(playerRepository).save(player);
    }

    @Test
    @DisplayName("setFreeAgentVisibility — throws if no player profile")
    void setFreeAgentVisibility_noProfile_throws() {
        User user = User.builder().id(1L).email("p@test.com").build();
        when(userService.findByEmail("p@test.com")).thenReturn(user);
        when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.empty());

        assertThrows(RuntimeException.class,
                () -> playerService.setFreeAgentVisibility("p@test.com", true));
    }

    // ───────────────────────── releasePlayer ─────────────────────────

    @Nested
    @DisplayName("releasePlayer")
    class ReleasePlayer {

        private User staff(Long id, String email) {
            return User.builder().id(id).email(email).firstName("Coach").lastName("X").build();
        }

        private Player playerOnTeamWithStaff(Long playerId, User staffUser, Long teamId) {
            Team team = Team.builder().id(teamId).name("Sharks").build();
            TeamStaff ts = TeamStaff.builder().user(staffUser).team(team).build();
            team.setStaff(new ArrayList<>(List.of(ts)));

            Player p = Player.builder()
                    .id(playerId)
                    .firstName("A")
                    .lastName("B")
                    .team(team)
                    .user(User.builder().id(555L).email("player@x.com").build())
                    .openToOffers(true)
                    .freeAgentVisible(true)
                    .build();
            return p;
        }

        @Test
        @DisplayName("Happy path — saves ReleaseRecord + RosterMovement, notifies player, resets player state")
        void happyPath_writesRecordsAndNotifies() {
            User coach = staff(1L, "coach@x.com");
            Player target = playerOnTeamWithStaff(42L, coach, 9L);

            when(userService.findByEmail("coach@x.com")).thenReturn(coach);
            when(playerRepository.findById(42L)).thenReturn(Optional.of(target));

            playerService.releasePlayer("coach@x.com", 42L);

            // Player reset via Player.release()
            assertNull(target.getTeam());
            assertEquals("FREE_AGENT", target.getStatus());

            // ReleaseRecord audit
            ArgumentCaptor<ReleaseRecord> rrCaptor = ArgumentCaptor.forClass(ReleaseRecord.class);
            verify(releaseRecordRepository).save(rrCaptor.capture());
            ReleaseRecord rr = rrCaptor.getValue();
            assertEquals(42L, rr.getPlayerId());
            assertEquals(9L, rr.getTeamId());
            assertEquals("Sharks", rr.getTeamName());
            assertEquals("COACH_RELEASE", rr.getReason());
            assertEquals(1L, rr.getReleasedByUserId());

            // RosterMovement audit
            ArgumentCaptor<RosterMovement> rmCaptor = ArgumentCaptor.forClass(RosterMovement.class);
            verify(rosterMovementRepository).save(rmCaptor.capture());
            RosterMovement rm = rmCaptor.getValue();
            assertEquals("RELEASE", rm.getMovementType());
            assertEquals("COACH_RELEASE", rm.getSource());
            assertEquals("Sharks", rm.getTeamName());

            // Notification
            verify(notificationPort).send(
                    eq(555L), eq("TEAM_LEAVE"),
                    contains("released from Sharks"),
                    anyString(), any());

            verify(playerRepository).save(target);
        }

        @Test
        @DisplayName("Target player not on any team — throws, saves nothing, notifies nothing")
        void notOnTeam_throwsAndNothingPersisted() {
            User coach = staff(1L, "coach@x.com");
            Player target = Player.builder().id(42L).team(null).firstName("A").lastName("B").build();

            when(userService.findByEmail("coach@x.com")).thenReturn(coach);
            when(playerRepository.findById(42L)).thenReturn(Optional.of(target));

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> playerService.releasePlayer("coach@x.com", 42L));
            assertTrue(ex.getMessage().toLowerCase().contains("not on any team"));

            verify(releaseRecordRepository, never()).save(any());
            verify(rosterMovementRepository, never()).save(any());
            verifyNoInteractions(notificationPort);
        }

        @Test
        @DisplayName("Staff not on target's team — throws 'not authorized', nothing persisted")
        void notAuthorized_throwsAndNothingPersisted() {
            User realStaff = staff(1L, "coach@x.com");
            User otherStaff = staff(99L, "someone-else@x.com");
            Player target = playerOnTeamWithStaff(42L, otherStaff, 9L);

            when(userService.findByEmail("coach@x.com")).thenReturn(realStaff);
            when(playerRepository.findById(42L)).thenReturn(Optional.of(target));

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> playerService.releasePlayer("coach@x.com", 42L));
            assertTrue(ex.getMessage().toLowerCase().contains("not authorized"));

            verify(releaseRecordRepository, never()).save(any());
            verify(rosterMovementRepository, never()).save(any());
            verifyNoInteractions(notificationPort);
        }
    }

    // ───────────────────────── updateFootballProfile ─────────────────────────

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
                    .bio("new bio")
                    .position("WR")
                    .number("7")
                    .height("6'0\"")
                    .weight("180")
                    .jerseySize("L")
                    .shortsSize("M")
                    .schoolClub("ClubX")
                    .videoUrl("http://v.example/v")
                    .openToOffers("true")
                    .build();

            when(userService.findByEmail("coach@x.com")).thenReturn(coach);
            when(playerRepository.findById(42L)).thenReturn(Optional.of(p));

            playerService.updateFootballProfile("coach@x.com", 42L, req);

            assertEquals("new bio", p.getBio());
            assertEquals("WR", p.getTeamPosition());
            assertEquals(7, p.getNumber());
            assertEquals("6'0\"", p.getHeight());
            assertEquals("180", p.getWeight());
            assertEquals("L", p.getJerseySize());
            assertEquals("M", p.getShortsSize());
            assertEquals("ClubX", p.getSchoolClub());
            assertEquals("http://v.example/v", p.getVideoUrl());
            assertTrue(p.getOpenToOffers());
            verify(playerRepository).save(p);
        }

        @Test
        @DisplayName("Invalid number format is silently ignored, save still fires")
        void invalidNumber_silentlyIgnored() {
            User coach = User.builder().id(1L).email("coach@x.com").build();
            Team team = teamWithStaff(coach);
            Player p = Player.builder().id(42L).team(team).number(5).build();

            UpdateFootballProfileRequest req = UpdateFootballProfileRequest.builder()
                    .number("not-a-number").build();

            when(userService.findByEmail("coach@x.com")).thenReturn(coach);
            when(playerRepository.findById(42L)).thenReturn(Optional.of(p));

            playerService.updateFootballProfile("coach@x.com", 42L, req);

            // Number unchanged; save still invoked (other fields might be set later)
            assertEquals(5, p.getNumber());
            verify(playerRepository).save(p);
        }

        @Test
        @DisplayName("Blank number string clears the number field")
        void blankNumber_clearsNumber() {
            User coach = User.builder().id(1L).email("coach@x.com").build();
            Team team = teamWithStaff(coach);
            Player p = Player.builder().id(42L).team(team).number(5).build();

            UpdateFootballProfileRequest req = UpdateFootballProfileRequest.builder()
                    .number("").build();

            when(userService.findByEmail("coach@x.com")).thenReturn(coach);
            when(playerRepository.findById(42L)).thenReturn(Optional.of(p));

            playerService.updateFootballProfile("coach@x.com", 42L, req);

            assertNull(p.getNumber());
            verify(playerRepository).save(p);
        }

        @Test
        @DisplayName("Target player not on a team — throws, nothing saved")
        void notOnTeam_throws() {
            User coach = User.builder().id(1L).email("coach@x.com").build();
            Player p = Player.builder().id(42L).team(null).build();

            when(userService.findByEmail("coach@x.com")).thenReturn(coach);
            when(playerRepository.findById(42L)).thenReturn(Optional.of(p));

            assertThrows(IllegalStateException.class,
                    () -> playerService.updateFootballProfile("coach@x.com", 42L,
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
                    () -> playerService.updateFootballProfile("coach@x.com", 42L,
                            UpdateFootballProfileRequest.builder().bio("x").build()));
            assertTrue(ex.getMessage().toLowerCase().contains("not authorized"));
            verify(playerRepository, never()).save(any());
        }

        @Test
        @DisplayName("Null fields in request are not applied — existing values preserved")
        void nullFields_preserveExisting() {
            User coach = User.builder().id(1L).email("coach@x.com").build();
            Team team = teamWithStaff(coach);
            Player p = Player.builder().id(42L).team(team)
                    .bio("existing").height("5'10\"").build();

            // All fields null — nothing to apply
            UpdateFootballProfileRequest req = UpdateFootballProfileRequest.builder().build();

            when(userService.findByEmail("coach@x.com")).thenReturn(coach);
            when(playerRepository.findById(42L)).thenReturn(Optional.of(p));

            playerService.updateFootballProfile("coach@x.com", 42L, req);

            assertEquals("existing", p.getBio());
            assertEquals("5'10\"", p.getHeight());
            verify(playerRepository).save(p);
        }
    }

    // ───────────────────────── updateActiveCardTier (#582) ─────────────────────────

    @Nested
    @DisplayName("updateActiveCardTier — server-side unlock validation")
    class UpdateActiveCardTier {

        private Player minimalPlayer() {
            User u = User.builder().id(1L).email("p@test.com").build();
            return Player.builder().id(10L).user(u).build();
        }

        private Player completeProfilePlayer() {
            User u = User.builder().id(1L).email("p@test.com").build();
            return Player.builder()
                    .id(10L).user(u)
                    .firstName("A").lastName("B").position("QB")
                    .height("6'0\"").weight("180").city("Montreal").provinceState("QC")
                    .number(7).dob("2000-01-01").gender("M").bio("bio")
                    .preferredDivision(Division.ELITE)
                    .build();
        }

        @Test
        @DisplayName("Tier 1 always allowed — no gate check, saves with tier=1")
        void tier1_alwaysAllowed() {
            User u = User.builder().id(1L).email("p@test.com").build();
            Player p = minimalPlayer();
            PlayerDTO dto = PlayerDTO.builder().id(10L).activeCardTier(1).build();

            when(userService.findByEmail("p@test.com")).thenReturn(u);
            when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.of(p));
            when(playerMapper.toDTO(p)).thenReturn(dto);

            playerService.updateActiveCardTier("p@test.com", 1);

            assertEquals(1, p.getActiveCardTier());
            verify(playerRepository).save(p);
        }

        @Test
        @DisplayName("Tier 2 requires a complete profile — throws when incomplete")
        void tier2_incompleteProfile_throws() {
            User u = User.builder().id(1L).email("p@test.com").build();
            Player p = minimalPlayer();  // no position/height/etc.

            when(userService.findByEmail("p@test.com")).thenReturn(u);
            when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.of(p));

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> playerService.updateActiveCardTier("p@test.com", 2));
            assertTrue(ex.getMessage().toLowerCase().contains("complete profile"));
            verify(playerRepository, never()).save(any());
        }

        @Test
        @DisplayName("Tier 2 allowed when profile is complete")
        void tier2_completeProfile_allowed() {
            User u = User.builder().id(1L).email("p@test.com").build();
            Player p = completeProfilePlayer();
            PlayerDTO dto = PlayerDTO.builder().id(10L).activeCardTier(2).build();

            when(userService.findByEmail("p@test.com")).thenReturn(u);
            when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.of(p));
            when(playerMapper.toDTO(p)).thenReturn(dto);

            playerService.updateActiveCardTier("p@test.com", 2);

            assertEquals(2, p.getActiveCardTier());
            verify(playerRepository).save(p);
        }

        @Test
        @DisplayName("Tier 3 requires team membership — throws without a team")
        void tier3_noTeam_throws() {
            User u = User.builder().id(1L).email("p@test.com").build();
            Player p = minimalPlayer();  // team is null

            when(userService.findByEmail("p@test.com")).thenReturn(u);
            when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.of(p));

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> playerService.updateActiveCardTier("p@test.com", 3));
            assertTrue(ex.getMessage().toLowerCase().contains("team membership"));
            verify(playerRepository, never()).save(any());
        }

        @Test
        @DisplayName("Tier 3 allowed with a team")
        void tier3_withTeam_allowed() {
            User u = User.builder().id(1L).email("p@test.com").build();
            Player p = minimalPlayer();
            p.setTeam(Team.builder().id(9L).name("Sharks").build());
            PlayerDTO dto = PlayerDTO.builder().id(10L).activeCardTier(3).build();

            when(userService.findByEmail("p@test.com")).thenReturn(u);
            when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.of(p));
            when(playerMapper.toDTO(p)).thenReturn(dto);

            playerService.updateActiveCardTier("p@test.com", 3);

            assertEquals(3, p.getActiveCardTier());
            verify(playerRepository).save(p);
        }

        @Test
        @DisplayName("Tier 4 requires maxUnlockedCardTier >= 4 — throws when lower")
        void tier4_insufficientUnlock_throws() {
            User u = User.builder().id(1L).email("p@test.com").build();
            Player p = minimalPlayer();
            p.setMaxUnlockedCardTier(3);  // card not purchased yet

            when(userService.findByEmail("p@test.com")).thenReturn(u);
            when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.of(p));

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> playerService.updateActiveCardTier("p@test.com", 4));
            assertTrue(ex.getMessage().toLowerCase().contains("card purchase"));
            verify(playerRepository, never()).save(any());
        }

        @Test
        @DisplayName("Tier 4 — null maxUnlockedCardTier defaults to 1 for gate check (throws)")
        void tier4_nullMax_treatedAsOne_throws() {
            User u = User.builder().id(1L).email("p@test.com").build();
            Player p = minimalPlayer();
            p.setMaxUnlockedCardTier(null);

            when(userService.findByEmail("p@test.com")).thenReturn(u);
            when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.of(p));

            assertThrows(IllegalStateException.class,
                    () -> playerService.updateActiveCardTier("p@test.com", 4));
            verify(playerRepository, never()).save(any());
        }

        @Test
        @DisplayName("Tier 4 allowed when maxUnlockedCardTier >= 4")
        void tier4_fullyUnlocked_allowed() {
            User u = User.builder().id(1L).email("p@test.com").build();
            Player p = minimalPlayer();
            p.setMaxUnlockedCardTier(4);
            PlayerDTO dto = PlayerDTO.builder().id(10L).activeCardTier(4).build();

            when(userService.findByEmail("p@test.com")).thenReturn(u);
            when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.of(p));
            when(playerMapper.toDTO(p)).thenReturn(dto);

            playerService.updateActiveCardTier("p@test.com", 4);

            assertEquals(4, p.getActiveCardTier());
            verify(playerRepository).save(p);
        }

        @Test
        @DisplayName("Tier 0 rejected with IllegalArgumentException — no repository touched")
        void invalidTier_zero_throws() {
            assertThrows(IllegalArgumentException.class,
                    () -> playerService.updateActiveCardTier("p@test.com", 0));
            verifyNoInteractions(playerRepository);
        }

        @Test
        @DisplayName("Tier 5 rejected with IllegalArgumentException — no repository touched")
        void invalidTier_tooHigh_throws() {
            assertThrows(IllegalArgumentException.class,
                    () -> playerService.updateActiveCardTier("p@test.com", 5));
            verifyNoInteractions(playerRepository);
        }

        @Test
        @DisplayName("Null tier rejected with IllegalArgumentException — no repository touched")
        void invalidTier_null_throws() {
            assertThrows(IllegalArgumentException.class,
                    () -> playerService.updateActiveCardTier("p@test.com", null));
            verifyNoInteractions(playerRepository);
        }

        @Test
        @DisplayName("No player profile for user — throws RuntimeException")
        void noProfile_throws() {
            User u = User.builder().id(1L).email("p@test.com").build();
            when(userService.findByEmail("p@test.com")).thenReturn(u);
            when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.empty());

            assertThrows(RuntimeException.class,
                    () -> playerService.updateActiveCardTier("p@test.com", 1));
        }
    }

    // ───────────────────────── countByStatus (dashboard delegate) ─────────────────────────

    @Test
    @DisplayName("countByStatus delegates to PlayerRepository#countByStatus")
    void countByStatus_delegatesToRepository() {
        when(playerRepository.countByStatus("FREE_AGENT")).thenReturn(42L);

        assertEquals(42L, playerService.countByStatus("FREE_AGENT"));
        verify(playerRepository).countByStatus("FREE_AGENT");
    }

    // ───────────────────────── findFirstByUserId contract (pin call shape) ──────────────────
    //
    // Every email-keyed flow (getMyPlayer, getMyTeam, toggleFreeAgentVisibility,
    // setFreeAgentVisibility, findByUserEmail, updateActiveCardTier, verifyPlayer
    // in self-mode) consults findFirstByUserId — not findByUserId (list variant).
    // Switching variant during W6 would silently change behaviour if a user has
    // multiple player rows: findByUserId returns all, findFirstByUserId returns
    // the first by primary-key order. Pin the call shape on one representative
    // flow so a switch breaks fast.

    @Test
    @DisplayName("findByUserEmail calls PlayerRepository#findFirstByUserId (not findByUserId)")
    void findByUserEmail_usesFindFirstByUserId() {
        User user = User.builder().id(1L).email("p@test.com").build();
        Player player = Player.builder().id(10L).build();
        when(userService.findByEmail("p@test.com")).thenReturn(user);
        when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.of(player));

        playerService.findByUserEmail("p@test.com");

        verify(playerRepository).findFirstByUserId(1L);
        verify(playerRepository, never()).findByUserId(anyLong());
    }

    @Test
    @DisplayName("getMyPlayer calls PlayerRepository#findFirstByUserId (not findByUserId)")
    void getMyPlayer_usesFindFirstByUserId() {
        User user = User.builder().id(1L).email("p@test.com").build();
        Player player = Player.builder().id(10L).user(user).build();
        when(userService.findByEmail("p@test.com")).thenReturn(user);
        when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.of(player));
        when(playerMapper.toDTO(player)).thenReturn(PlayerDTO.builder().build());
        when(playerDivisionAssignmentRepository.findByPlayerIdAndStatus(anyLong(), any()))
                .thenReturn(List.of());

        playerService.getMyPlayer("p@test.com");

        verify(playerRepository).findFirstByUserId(1L);
        verify(playerRepository, never()).findByUserId(anyLong());
    }
}
