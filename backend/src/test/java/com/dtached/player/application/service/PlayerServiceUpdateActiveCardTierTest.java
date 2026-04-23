package com.dtached.player.application.service;

import com.dtached.auth.application.service.UserService;
import com.dtached.auth.domain.entity.User;
import com.dtached.audit.infrastructure.repository.ReleaseRecordRepository;
import com.dtached.audit.infrastructure.repository.RosterMovementRepository;
import com.dtached.notification.port.NotificationPort;
import com.dtached.player.api.response.PlayerDTO;
import com.dtached.player.domain.entity.Player;
import com.dtached.player.infrastructure.mapper.PlayerMapper;
import com.dtached.player.infrastructure.repository.PlayerDivisionAssignmentRepository;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.shared.domain.enums.Division;
import com.dtached.team.application.service.TeamService;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.infrastructure.repository.TeamRepository;
import com.dtached.team.infrastructure.repository.TeamRequestRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PlayerServiceUpdateActiveCardTierTest {

    @Mock PlayerRepository playerRepository;
    @Mock UserService userService;
    @Mock PlayerMapper playerMapper;
    @Mock ReleaseRecordRepository releaseRecordRepository;
    @Mock RosterMovementRepository rosterMovementRepository;
    @Mock NotificationPort notificationPort;
    @Mock TeamRepository teamRepository;
    @Mock TeamRequestRepository teamRequestRepository;
    @Mock TeamService teamService;
    @Mock PlayerDivisionAssignmentRepository playerDivisionAssignmentRepository;

    // Collaborators split out in W6 (issue #681).
    PlayerVerificationService playerVerificationService;
    PlayerFreeAgentService playerFreeAgentService;
    PlayerProfileService playerProfileService;
    PlayerService service;

    User user;
    Player player;

    @BeforeEach
    void setUp() {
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
        service = new PlayerService(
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
        user = User.builder().email("p@example.com").emailConfirmed(false).build();
        user.setId(1L);
        player = Player.builder()
                .firstName("A").lastName("B")
                .activeCardTier(1).maxUnlockedCardTier(1).build();
        player.setId(10L);

        when(userService.findByEmail("p@example.com")).thenReturn(user);
        when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.of(player));
        lenient().when(playerMapper.toDTO(any())).thenReturn(new PlayerDTO());
    }

    /** Fills every required profile field so {@link Player#isProfileComplete()} returns true. */
    private void completeProfile() {
        player.setFirstName("Alex");
        player.setLastName("Brown");
        player.setPosition("QB");
        player.setHeight("5'11\"");
        player.setWeight("178");
        player.setCity("Montreal");
        player.setProvinceState("QC");
        player.setNumber(7);
        player.setDob("2008-01-01");
        player.setGender("Boy");
        player.setBio("LB out of MTL.");
        player.setPreferredDivision(Division.U18);
    }

    @Test
    void tier1_alwaysAllowed() {
        service.updateActiveCardTier("p@example.com", 1);
        assertThat(player.getActiveCardTier()).isEqualTo(1);
    }

    @Test
    void tier2_rejectedWhenProfileIncomplete() {
        assertThatThrownBy(() -> service.updateActiveCardTier("p@example.com", 2))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("complete profile");
    }

    @Test
    void tier2_rejectedWhenOnlyBioMissing() {
        completeProfile();
        player.setBio(null);
        assertThatThrownBy(() -> service.updateActiveCardTier("p@example.com", 2))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void tier2_acceptedWhenProfileComplete() {
        completeProfile();
        service.updateActiveCardTier("p@example.com", 2);
        assertThat(player.getActiveCardTier()).isEqualTo(2);
    }

    @Test
    void tier3_rejectedWhenNoTeam() {
        assertThatThrownBy(() -> service.updateActiveCardTier("p@example.com", 3))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("team");
    }

    @Test
    void tier3_acceptedWhenOnTeamEvenIfProfileIncomplete() {
        Team team = Team.builder().name("Bandits").build();
        team.setId(5L);
        player.setTeam(team);
        service.updateActiveCardTier("p@example.com", 3);
        assertThat(player.getActiveCardTier()).isEqualTo(3);
    }

    @Test
    void tier4_rejectedWhenNotPurchased() {
        assertThatThrownBy(() -> service.updateActiveCardTier("p@example.com", 4))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("purchase");
    }

    @Test
    void tier4_acceptedWhenMaxUnlockedReachesFour() {
        player.setMaxUnlockedCardTier(4);
        service.updateActiveCardTier("p@example.com", 4);
        assertThat(player.getActiveCardTier()).isEqualTo(4);
    }
}
