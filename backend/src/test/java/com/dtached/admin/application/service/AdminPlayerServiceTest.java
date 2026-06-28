package com.dtached.admin.application.service;


import com.dtached.audit.application.service.AuditService;
import com.dtached.admin.api.request.AdminPlayerUpsertRequest;
import com.dtached.admin.api.request.UpdatePlayerPhotoRequest;
import com.dtached.admin.api.request.UpdatePlayerStatsRequest;
import com.dtached.admin.api.request.UpdatePricingTierRequest;
import com.dtached.admin.api.request.UpdateScoutingProfileRequest;
import com.dtached.player.api.response.PlayerDTO;
import com.dtached.player.infrastructure.mapper.PlayerMapper;
import com.dtached.player.domain.entity.Player;
import com.dtached.payment.domain.entity.PricingTier;
import com.dtached.team.domain.entity.Team;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.payment.infrastructure.repository.PricingTierRepository;
import com.dtached.team.infrastructure.repository.TeamRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("AdminPlayerService")
class AdminPlayerServiceTest {

    @Mock private PlayerRepository playerRepository;
    @Mock private TeamRepository teamRepository;
    @Mock private PricingTierRepository pricingTierRepository;
    @Mock private PlayerMapper playerMapper;
    @Mock private AuditService auditService;
    @Mock private com.dtached.player.application.service.ProfileReviewService profileReviewService;

    @InjectMocks private AdminPlayerService adminPlayerService;

    private Player buildPlayer(Long id, String firstName, String lastName, String status) {
        return Player.builder()
                .id(id)
                .firstName(firstName)
                .lastName(lastName)
                .status(status)
                .isVerified(false)
                .jerseyConfirmed(false)
                .openToOffers(false)
                .build();
    }

    // ─── createPlayer() ───

    @Nested
    @DisplayName("createPlayer()")
    class CreatePlayer {

        @Test
        @DisplayName("saves player with ON_TEAM status when teamId is provided")
        void shouldCreatePlayerOnTeam() {
            Team team = Team.builder().id(1L).name("Storm FC").status("APPROVED").build();
            AdminPlayerUpsertRequest req = AdminPlayerUpsertRequest.builder()
                    .firstName("Alice")
                    .lastName("Roy")
                    .teamId(1L)
                    .position("QB")
                    .build();
            Player saved = buildPlayer(10L, "Alice", "Roy", "ON_TEAM");
            saved.setTeam(team);
            PlayerDTO dto = PlayerDTO.builder().id(10L).name("Alice Roy").build();

            when(teamRepository.findById(1L)).thenReturn(Optional.of(team));
            when(playerRepository.save(any(Player.class))).thenReturn(saved);
            when(playerMapper.toDTO(saved)).thenReturn(dto);

            PlayerDTO result = adminPlayerService.createPlayer(req);

            assertThat(result.getId()).isEqualTo(10L);
            ArgumentCaptor<Player> captor = ArgumentCaptor.forClass(Player.class);
            verify(playerRepository).save(captor.capture());
            assertThat(captor.getValue().getStatus()).isEqualTo("ON_TEAM");
            verify(auditService).logAction(eq("PLAYERS"), eq(10L), eq("CREATE"), any(), any(), anyString());
        }

        @Test
        @DisplayName("saves player with FREE_AGENT status when teamId is null")
        void shouldCreateFreeAgentWhenNoTeam() {
            AdminPlayerUpsertRequest req = AdminPlayerUpsertRequest.builder()
                    .firstName("Bob")
                    .lastName("Tremblay")
                    .teamId(null)
                    .build();
            Player saved = buildPlayer(11L, "Bob", "Tremblay", "FREE_AGENT");
            PlayerDTO dto = PlayerDTO.builder().id(11L).name("Bob Tremblay").build();

            when(playerRepository.save(any(Player.class))).thenReturn(saved);
            when(playerMapper.toDTO(saved)).thenReturn(dto);

            PlayerDTO result = adminPlayerService.createPlayer(req);

            assertThat(result.getId()).isEqualTo(11L);
            ArgumentCaptor<Player> captor = ArgumentCaptor.forClass(Player.class);
            verify(playerRepository).save(captor.capture());
            assertThat(captor.getValue().getStatus()).isEqualTo("FREE_AGENT");
        }

        @Test
        @DisplayName("throws IllegalArgumentException when first name is blank")
        void shouldRejectBlankFirstName() {
            AdminPlayerUpsertRequest req = AdminPlayerUpsertRequest.builder()
                    .firstName("  ")
                    .lastName("Roy")
                    .build();

            assertThatThrownBy(() -> adminPlayerService.createPlayer(req))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("First name");
        }
    }

    // ─── updatePlayer() ───

    @Nested
    @DisplayName("updatePlayer()")
    class UpdatePlayer {

        @Test
        @DisplayName("updates player fields that are non-null and non-blank")
        void shouldUpdateProvidedFields() {
            Player player = buildPlayer(5L, "Old", "Name", "ON_TEAM");
            PlayerDTO dto = PlayerDTO.builder().id(5L).name("New Name").build();
            AdminPlayerUpsertRequest req = AdminPlayerUpsertRequest.builder()
                    .firstName("New")
                    .lastName("Name")
                    .position("WR")
                    .build();

            when(playerRepository.findById(5L)).thenReturn(Optional.of(player));
            when(playerMapper.toDTO(player)).thenReturn(dto);

            adminPlayerService.updatePlayer(5L, req);

            assertThat(player.getFirstName()).isEqualTo("New");
            assertThat(player.getLastName()).isEqualTo("Name");
            assertThat(player.getPosition()).isEqualTo("WR");
            verify(playerRepository).save(player);
            verify(auditService).logAction(eq("PLAYERS"), eq(5L), eq("UPDATE"), any(), any(), anyString());
        }

        @Test
        @DisplayName("throws RuntimeException when player not found")
        void shouldThrowWhenPlayerNotFound() {
            when(playerRepository.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> adminPlayerService.updatePlayer(999L,
                    AdminPlayerUpsertRequest.builder().firstName("X").lastName("Y").build()))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessageContaining("Player not found");
        }

        @Test
        @DisplayName("keeps the player on their team when the real teamId is resent (#977)")
        void shouldKeepTeamWhenTeamIdResent() {
            Player player = buildPlayer(6L, "Ros", "Tered", "ON_TEAM");
            Team team = Team.builder().id(1L).name("Storm FC").status("APPROVED").build();
            player.setTeam(team);
            PlayerDTO dto = PlayerDTO.builder().id(6L).name("Ros Tered").build();
            when(playerRepository.findById(6L)).thenReturn(Optional.of(player));
            when(teamRepository.findById(1L)).thenReturn(Optional.of(team));
            when(playerMapper.toDTO(player)).thenReturn(dto);

            // The editor now resends the real teamId (PlayerDTO carries it) — the
            // player must stay rostered, not get released to FREE_AGENT.
            AdminPlayerUpsertRequest req = AdminPlayerUpsertRequest.builder()
                    .firstName("Ros").lastName("Tered").jerseyNumber(9).teamId(1L).build();

            adminPlayerService.updatePlayer(6L, req);

            assertThat(player.getTeam()).isSameAs(team);
            assertThat(player.getStatus()).isEqualTo("ON_TEAM");
            assertThat(player.getNumber()).isEqualTo(9);
        }
    }

    // ─── deletePlayer() ───

    @Nested
    @DisplayName("deletePlayer()")
    class DeletePlayer {

        @Test
        @DisplayName("deletes player and logs audit action")
        void shouldDeleteAndAudit() {
            Player player = buildPlayer(3L, "Jake", "Lalonde", "ON_TEAM");
            when(playerRepository.findById(3L)).thenReturn(Optional.of(player));

            adminPlayerService.deletePlayer(3L);

            verify(playerRepository).delete(player);
            verify(auditService).logAction(eq("PLAYERS"), eq(3L), eq("DELETE"), any(), any(), anyString());
        }

        @Test
        @DisplayName("throws RuntimeException when player not found")
        void shouldThrowWhenNotFound() {
            when(playerRepository.findById(404L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> adminPlayerService.deletePlayer(404L))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessageContaining("Player not found");
        }
    }

    // ─── getPlayers() ───

    @Nested
    @DisplayName("getPlayers()")
    class GetPlayers {

        @Test
        @DisplayName("returns all players when no filters are provided")
        void shouldReturnAllWhenNoFilters() {
            List<Player> all = List.of(buildPlayer(1L, "A", "B", "ON_TEAM"));
            when(playerRepository.findAll()).thenReturn(all);

            List<Player> result = adminPlayerService.getPlayers(null, null);

            assertThat(result).hasSize(1);
            verify(playerRepository).findAll();
        }

        @Test
        @DisplayName("filters by status only when position is null")
        void shouldFilterByStatusOnly() {
            List<Player> freeAgents = List.of(buildPlayer(2L, "C", "D", "FREE_AGENT"));
            when(playerRepository.findByStatus("FREE_AGENT")).thenReturn(freeAgents);

            List<Player> result = adminPlayerService.getPlayers("FREE_AGENT", null);

            assertThat(result).hasSize(1);
            verify(playerRepository).findByStatus("FREE_AGENT");
        }

        @Test
        @DisplayName("filters by both status and position when both provided")
        void shouldFilterByStatusAndPosition() {
            List<Player> qbs = List.of(buildPlayer(3L, "E", "F", "ON_TEAM"));
            when(playerRepository.findByStatusAndPosition("ON_TEAM", "QB")).thenReturn(qbs);

            List<Player> result = adminPlayerService.getPlayers("ON_TEAM", "QB");

            assertThat(result).hasSize(1);
            verify(playerRepository).findByStatusAndPosition("ON_TEAM", "QB");
        }
    }

    // ─── graceVerifyPlayer() ───

    @Nested
    @DisplayName("graceVerifyPlayer()")
    class GraceVerifyPlayer {

        @Test
        @DisplayName("sets isVerified to true")
        void shouldVerifyPlayer() {
            Player player = buildPlayer(7L, "Verified", "Player", "ON_TEAM");
            when(playerRepository.findById(7L)).thenReturn(Optional.of(player));

            adminPlayerService.graceVerifyPlayer(7L);

            assertThat(player.getIsVerified()).isTrue();
            verify(playerRepository).save(player);
        }
    }

    // ─── overrideWaiverStatus() ───

    @Nested
    @DisplayName("overrideWaiverStatus()")
    class OverrideWaiverStatus {

        @Test
        @DisplayName("sets waiver status and waiverSignedAt when status is SIGNED")
        void shouldSetWaiverSignedAt() {
            Player player = buildPlayer(8L, "Waiver", "Test", "ON_TEAM");
            when(playerRepository.findById(8L)).thenReturn(Optional.of(player));

            adminPlayerService.overrideWaiverStatus(8L, "SIGNED", "admin@test.com");

            assertThat(player.getWaiverStatus()).isEqualTo("SIGNED");
            assertThat(player.getWaiverSignedAt()).isNotNull();
            verify(playerRepository).save(player);
            verify(auditService).logAction(eq("PLAYERS"), eq(8L), eq("WAIVER_OVERRIDE"), any(), any(), anyString());
        }

        @Test
        @DisplayName("sets waiver status without waiverSignedAt when status is not SIGNED")
        void shouldNotSetWaiverSignedAtForOtherStatus() {
            Player player = buildPlayer(9L, "Waiver", "Pending", "ON_TEAM");
            when(playerRepository.findById(9L)).thenReturn(Optional.of(player));

            adminPlayerService.overrideWaiverStatus(9L, "PENDING", "admin@test.com");

            assertThat(player.getWaiverStatus()).isEqualTo("PENDING");
            assertThat(player.getWaiverSignedAt()).isNull();
        }
    }

    // ─── updateScoutingProfile() ───

    @Nested
    @DisplayName("updateScoutingProfile()")
    class UpdateScoutingProfile {

        @Test
        @DisplayName("updates only the provided scouting fields and audits")
        void shouldPatchProvidedFields() {
            Player player = buildPlayer(20L, "Mia", "Tremblay", "ON_TEAM");
            player.setBio("old bio");
            player.setPosition("WR");
            player.setHeight("160");
            player.setWeight("55");
            player.setGraduationYear(2026);
            PlayerDTO dto = PlayerDTO.builder().id(20L).name("Mia Tremblay").build();

            when(playerRepository.findById(20L)).thenReturn(Optional.of(player));
            when(playerRepository.save(player)).thenReturn(player);
            when(playerMapper.toDTO(player)).thenReturn(dto);

            UpdateScoutingProfileRequest req = UpdateScoutingProfileRequest.builder()
                    .bio("Two-way star, captain 2025")
                    .heightCm(178)
                    .weightKg(72)
                    .graduationYear(2027)
                    .teamHistory("[{\"team\":\"Storm FC\",\"start\":\"2023\"}]")
                    .awards("[\"All-Star 2024\"]")
                    .scoutingSlug("mia-tremblay-wr-2027")
                    .build();

            PlayerDTO result = adminPlayerService.updateScoutingProfile(20L, req, "admin@test.com");

            assertThat(result.getId()).isEqualTo(20L);
            assertThat(player.getBio()).isEqualTo("Two-way star, captain 2025");
            assertThat(player.getHeight()).isEqualTo("178");
            assertThat(player.getWeight()).isEqualTo("72");
            assertThat(player.getGraduationYear()).isEqualTo(2027);
            assertThat(player.getTeamHistory()).contains("Storm FC");
            assertThat(player.getAwards()).contains("All-Star 2024");
            assertThat(player.getScoutingSlug()).isEqualTo("mia-tremblay-wr-2027");
            // Position not in request → unchanged
            assertThat(player.getPosition()).isEqualTo("WR");
            verify(auditService).logAction(eq("PLAYERS"), eq(20L),
                    eq("SCOUTING_PROFILE_UPDATE"), any(), any(), anyString());
        }

        @Test
        @DisplayName("blank string clears the corresponding field")
        void shouldClearFieldOnBlank() {
            Player player = buildPlayer(21L, "Sam", "Roy", "ON_TEAM");
            player.setBio("existing");
            player.setScoutingSlug("sam-roy-qb-2026");
            PlayerDTO dto = PlayerDTO.builder().id(21L).name("Sam Roy").build();

            when(playerRepository.findById(21L)).thenReturn(Optional.of(player));
            when(playerRepository.save(player)).thenReturn(player);
            when(playerMapper.toDTO(player)).thenReturn(dto);

            UpdateScoutingProfileRequest req = UpdateScoutingProfileRequest.builder()
                    .bio("   ")
                    .build();

            adminPlayerService.updateScoutingProfile(21L, req, "admin@test.com");

            assertThat(player.getBio()).isNull();
            // untouched field stays put
            assertThat(player.getScoutingSlug()).isEqualTo("sam-roy-qb-2026");
        }

        @Test
        @DisplayName("throws when player not found")
        void shouldThrowWhenPlayerMissing() {
            when(playerRepository.findById(404L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> adminPlayerService.updateScoutingProfile(404L,
                    UpdateScoutingProfileRequest.builder().bio("x").build(),
                    "admin@test.com"))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessageContaining("Player not found");
        }
    }

    // ─── updatePhoto() ───

    @Nested
    @DisplayName("updatePhoto()")
    class UpdatePhoto {

        @Test
        @DisplayName("sets headshot + card photo, returns DTO, audits, and leaves team untouched")
        void shouldSetPhotosWithoutTouchingTeam() {
            Team team = Team.builder().id(2L).name("Storm FC").status("APPROVED").build();
            Player player = buildPlayer(40L, "Noah", "Bouchard", "ON_TEAM");
            player.setTeam(team);
            PlayerDTO dto = PlayerDTO.builder().id(40L).name("Noah Bouchard").build();
            when(playerRepository.findById(40L)).thenReturn(Optional.of(player));
            when(playerRepository.save(player)).thenReturn(player);
            when(playerMapper.toDTO(player)).thenReturn(dto);

            UpdatePlayerPhotoRequest req = UpdatePlayerPhotoRequest.builder()
                    .photoUrl("https://cdn.example.com/noah.jpg")
                    .cardPhotoUrl("https://cdn.example.com/noah-card.jpg")
                    .build();

            PlayerDTO result = adminPlayerService.updatePhoto(40L, req);

            assertThat(result.getId()).isEqualTo(40L);
            assertThat(player.getPhotoUrl()).isEqualTo("https://cdn.example.com/noah.jpg");
            assertThat(player.getCardPhotoUrl()).isEqualTo("https://cdn.example.com/noah-card.jpg");
            // the dedicated path must NOT release the player from their team
            assertThat(player.getTeam()).isSameAs(team);
            verify(auditService).logAction(eq("PLAYERS"), eq(40L), eq("PHOTO_UPDATE"), any(), any(), anyString());
        }

        @Test
        @DisplayName("leaves card photo unchanged when only the headshot is sent")
        void shouldPatchOnlyProvidedPhoto() {
            Player player = buildPlayer(41L, "Eve", "Lapointe", "FREE_AGENT");
            player.setCardPhotoUrl("https://cdn.example.com/existing-card.jpg");
            PlayerDTO dto = PlayerDTO.builder().id(41L).name("Eve Lapointe").build();
            when(playerRepository.findById(41L)).thenReturn(Optional.of(player));
            when(playerRepository.save(player)).thenReturn(player);
            when(playerMapper.toDTO(player)).thenReturn(dto);

            UpdatePlayerPhotoRequest req = UpdatePlayerPhotoRequest.builder()
                    .photoUrl("https://cdn.example.com/eve.jpg")
                    .build();

            adminPlayerService.updatePhoto(41L, req);

            assertThat(player.getPhotoUrl()).isEqualTo("https://cdn.example.com/eve.jpg");
            assertThat(player.getCardPhotoUrl()).isEqualTo("https://cdn.example.com/existing-card.jpg");
        }

        @Test
        @DisplayName("throws RuntimeException when player not found")
        void shouldThrowWhenPlayerMissing() {
            when(playerRepository.findById(404L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> adminPlayerService.updatePhoto(404L,
                    UpdatePlayerPhotoRequest.builder().photoUrl("x").build()))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessageContaining("Player not found");
        }
    }

    // ─── updateStats() ───

    @Nested
    @DisplayName("updateStats()")
    class UpdateStats {

        @Test
        @DisplayName("persists all provided season stat totals, returns DTO, and audits")
        void shouldPersistProvidedStatTotals() {
            Player player = buildPlayer(30L, "Dom", "Gagne", "ON_TEAM");
            PlayerDTO dto = PlayerDTO.builder().id(30L).name("Dom Gagne").build();
            when(playerRepository.findById(30L)).thenReturn(Optional.of(player));
            when(playerRepository.save(player)).thenReturn(player);
            when(playerMapper.toDTO(player)).thenReturn(dto);

            UpdatePlayerStatsRequest req = UpdatePlayerStatsRequest.builder()
                    .playerId(30L)
                    .stats(UpdatePlayerStatsRequest.Stats.builder()
                            .totalYards(420)
                            .totalCatches(31)
                            .totalTouchdowns(7)
                            .totalInterceptions(2)
                            .totalPassYards(180)
                            .totalPassAttempts(40)
                            .totalPassCompletions(28)
                            .totalSacks(3)
                            .build())
                    .build();

            PlayerDTO result = adminPlayerService.updateStats(req);

            assertThat(result.getId()).isEqualTo(30L);
            assertThat(player.getTotalYards()).isEqualTo(420);
            assertThat(player.getTotalCatches()).isEqualTo(31);
            assertThat(player.getTotalTouchdowns()).isEqualTo(7);
            assertThat(player.getTotalInterceptions()).isEqualTo(2);
            assertThat(player.getTotalPassYards()).isEqualTo(180);
            assertThat(player.getTotalPassAttempts()).isEqualTo(40);
            assertThat(player.getTotalPassCompletions()).isEqualTo(28);
            assertThat(player.getTotalSacks()).isEqualTo(3);
            verify(playerRepository).save(player);
            verify(auditService).logAction(eq("PLAYERS"), eq(30L), eq("STATS_UPDATE"), any(), any(), anyString());
        }

        @Test
        @DisplayName("leaves a stat unchanged when its value is null (partial update)")
        void shouldLeaveNullStatUnchanged() {
            Player player = buildPlayer(31L, "Lea", "Roy", "ON_TEAM");
            player.setTotalTouchdowns(9); // pre-existing value
            PlayerDTO dto = PlayerDTO.builder().id(31L).name("Lea Roy").build();
            when(playerRepository.findById(31L)).thenReturn(Optional.of(player));
            when(playerRepository.save(player)).thenReturn(player);
            when(playerMapper.toDTO(player)).thenReturn(dto);

            UpdatePlayerStatsRequest req = UpdatePlayerStatsRequest.builder()
                    .playerId(31L)
                    .stats(UpdatePlayerStatsRequest.Stats.builder()
                            .totalYards(50)
                            .build())
                    .build();

            adminPlayerService.updateStats(req);

            assertThat(player.getTotalYards()).isEqualTo(50);
            assertThat(player.getTotalTouchdowns()).isEqualTo(9); // untouched
        }

        @Test
        @DisplayName("throws RuntimeException when player not found")
        void shouldThrowWhenPlayerMissing() {
            when(playerRepository.findById(404L)).thenReturn(Optional.empty());

            UpdatePlayerStatsRequest req = UpdatePlayerStatsRequest.builder()
                    .playerId(404L)
                    .stats(UpdatePlayerStatsRequest.Stats.builder().totalYards(1).build())
                    .build();

            assertThatThrownBy(() -> adminPlayerService.updateStats(req))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessageContaining("Player not found");
        }
    }

    // ─── updatePricingTier() ───

    @Nested
    @DisplayName("updatePricingTier()")
    class UpdatePricingTier {

        @Test
        @DisplayName("updates priceCents, description, and isActive from provided fields")
        void shouldUpdateAllFields() {
            PricingTier tier = PricingTier.builder().id(1L).name("BASIC").priceCents(999).isActive(true).build();
            when(pricingTierRepository.findById(1L)).thenReturn(Optional.of(tier));
            when(pricingTierRepository.save(tier)).thenReturn(tier);

            UpdatePricingTierRequest data = UpdatePricingTierRequest.builder()
                    .priceCents(1999)
                    .description("Updated")
                    .isActive(false)
                    .build();
            PricingTier result = adminPlayerService.updatePricingTier(1L, data);

            assertThat(result.getPriceCents()).isEqualTo(1999);
            assertThat(result.getDescription()).isEqualTo("Updated");
            assertThat(result.getIsActive()).isFalse();
        }

        @Test
        @DisplayName("throws RuntimeException when pricing tier not found")
        void shouldThrowWhenTierNotFound() {
            when(pricingTierRepository.findById(999L)).thenReturn(Optional.empty());

            UpdatePricingTierRequest data = UpdatePricingTierRequest.builder().priceCents(100).build();
            assertThatThrownBy(() -> adminPlayerService.updatePricingTier(999L, data))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessageContaining("Pricing tier not found");
        }
    }
}
