package com.dtached.admin.application.service;


import com.dtached.admin.api.request.AdminGamePatchRequest;
import com.dtached.admin.api.response.AdminGameDetailResponse;
import com.dtached.admin.api.response.AdminGameStatusHistoryEntry;
import com.dtached.audit.application.service.AuditService;
import com.dtached.auth.domain.entity.User;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.event.api.response.GameDTO;
import com.dtached.event.application.service.ScheduleConflictService;
import com.dtached.event.application.service.ScheduleConflictService.ScheduleConflict;
import com.dtached.event.domain.entity.Field;
import com.dtached.event.domain.entity.GameStatusHistory;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.event.infrastructure.mapper.GameMapper;
import com.dtached.event.domain.entity.Game;
import com.dtached.team.domain.entity.Team;
import com.dtached.event.infrastructure.repository.FieldRepository;
import com.dtached.event.infrastructure.repository.GameRepository;
import com.dtached.event.infrastructure.repository.GameStatusHistoryRepository;
import com.dtached.team.infrastructure.repository.TeamRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("AdminGameService")
class AdminGameServiceTest {

    @Mock private GameRepository gameRepository;
    @Mock private TeamRepository teamRepository;
    @Mock private GameMapper gameMapper;
    @Mock private AuditService auditService;
    @Mock private GameStatusHistoryRepository gameStatusHistoryRepository;
    @Mock private UserRepository userRepository;
    @Mock private FieldRepository fieldRepository;
    @Mock private ScheduleConflictService scheduleConflictService;

    @InjectMocks private AdminGameService adminGameService;

    private Team buildTeam(Long id, String name) {
        return Team.builder().id(id).name(name).status("APPROVED").build();
    }

    // ─── getAllGames() ───

    @Nested
    @DisplayName("getAllGames()")
    class GetAllGames {

        @Test
        @DisplayName("returns mapped DTOs for all games")
        void shouldReturnAllGames() {
            Game game = new Game();
            game.setId(1L);
            GameDTO dto = GameDTO.builder().id(1L).status("scheduled").build();

            when(gameRepository.findAll()).thenReturn(List.of(game));
            when(gameMapper.toDTOList(List.of(game))).thenReturn(List.of(dto));

            List<GameDTO> result = adminGameService.getAllGames();

            assertThat(result).hasSize(1);
            assertThat(result.get(0).getId()).isEqualTo(1L);
        }

        @Test
        @DisplayName("returns empty list when no games exist")
        void shouldReturnEmptyList() {
            when(gameRepository.findAll()).thenReturn(List.of());
            when(gameMapper.toDTOList(List.of())).thenReturn(List.of());

            assertThat(adminGameService.getAllGames()).isEmpty();
        }
    }

    // ─── createOrUpdateGame() — CREATE branch ───

    @Nested
    @DisplayName("createOrUpdateGame() — create branch")
    class CreateGame {

        @Test
        @DisplayName("creates new game when DTO id is null and logs CREATE")
        void shouldCreateGameWhenIdIsNull() {
            Team home = buildTeam(1L, "Home FC");
            Team away = buildTeam(2L, "Away SC");

            GameDTO input = GameDTO.builder()
                    .id(null)
                    .homeTeamId(1L)
                    .awayTeamId(2L)
                    .status("scheduled")
                    .startTime("2026-06-28T14:00:00")
                    .build();

            Game savedGame = new Game();
            savedGame.setId(10L);
            GameDTO resultDto = GameDTO.builder().id(10L).status("scheduled").build();

            when(teamRepository.findById(1L)).thenReturn(Optional.of(home));
            when(teamRepository.findById(2L)).thenReturn(Optional.of(away));
            when(gameRepository.save(any(Game.class))).thenReturn(savedGame);
            when(gameMapper.toDTO(savedGame)).thenReturn(resultDto);

            GameDTO result = adminGameService.createOrUpdateGame(input);

            assertThat(result.getId()).isEqualTo(10L);
            verify(auditService).logAction(eq("GAMES"), eq(10L), eq("CREATE"), any(), any(), anyString());
        }

        @Test
        @DisplayName("throws IllegalArgumentException for malformed startTime")
        void shouldThrowForInvalidStartTime() {
            GameDTO input = GameDTO.builder()
                    .id(null)
                    .startTime("not-a-datetime")
                    .build();

            assertThatThrownBy(() -> adminGameService.createOrUpdateGame(input))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Invalid game start time");
        }

        @Test
        @DisplayName("throws RuntimeException when home team not found")
        void shouldThrowWhenHomeTeamNotFound() {
            GameDTO input = GameDTO.builder().id(null).homeTeamId(999L).build();
            when(teamRepository.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> adminGameService.createOrUpdateGame(input))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessageContaining("Home team not found");
        }
    }

    // ─── createOrUpdateGame() — UPDATE branch ───

    @Nested
    @DisplayName("createOrUpdateGame() — update branch")
    class UpdateGame {

        @Test
        @DisplayName("updates existing game fields and logs UPDATE")
        void shouldUpdateExistingGame() {
            Game existing = new Game();
            existing.setId(5L);
            existing.setStatus("scheduled");

            GameDTO input = GameDTO.builder()
                    .id(5L)
                    .status("live")
                    .homeScore(7)
                    .awayScore(0)
                    .build();

            Game savedGame = new Game();
            savedGame.setId(5L);
            GameDTO resultDto = GameDTO.builder().id(5L).status("live").homeScore(7).awayScore(0).build();

            when(gameRepository.findById(5L)).thenReturn(Optional.of(existing));
            when(gameRepository.save(any(Game.class))).thenReturn(savedGame);
            when(gameMapper.toDTO(savedGame)).thenReturn(resultDto);

            GameDTO result = adminGameService.createOrUpdateGame(input);

            assertThat(result.getStatus()).isEqualTo("live");
            assertThat(result.getHomeScore()).isEqualTo(7);

            ArgumentCaptor<Game> captor = ArgumentCaptor.forClass(Game.class);
            verify(gameRepository).save(captor.capture());
            // V118 normalises persisted status to canonical GameStatus.name()
            // (uppercase). The mapper-mocked DTO retains its lowercase fixture
            // value because mocks don't run the real mapper.
            assertThat(captor.getValue().getStatus()).isEqualTo("LIVE");
            assertThat(captor.getValue().getHomeScore()).isEqualTo(7);

            verify(auditService).logAction(eq("GAMES"), eq(5L), eq("UPDATE"), any(), any(), anyString());
        }

        @Test
        @DisplayName("throws RuntimeException when game id provided but game not found")
        void shouldThrowWhenGameNotFound() {
            GameDTO input = GameDTO.builder().id(404L).build();
            when(gameRepository.findById(404L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> adminGameService.createOrUpdateGame(input))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessageContaining("Game not found");
        }
    }

    // ─── getGameDetail() — A.7 / #729 admin game detail read ───

    @Nested
    @DisplayName("getGameDetail()")
    class GetGameDetail {

        @Test
        @DisplayName("returns response with admin-only fields and resolved timeline")
        void shouldReturnDetailWithTimeline() {
            Team home = buildTeam(1L, "Lions");
            Team away = buildTeam(2L, "Eagles");
            Game game = Game.builder()
                    .homeTeam(home).awayTeam(away)
                    .type("7v7").status("FINAL")
                    .homeScore(28).awayScore(21)
                    .notes("Ref review pending")
                    .isForfeit(false)
                    .build();
            game.setId(42L);

            GameStatusHistory row = GameStatusHistory.builder()
                    .game(game).fromStatus("LIVE").toStatus("FINAL")
                    .changedByUserId(9L).reason("time expired").build();
            row.setId(1L);
            row.setCreatedAt(LocalDateTime.of(2026, 4, 24, 17, 0));

            User u = new User();
            u.setId(9L);
            u.setFirstName("Taylor");
            u.setLastName("Kim");

            when(gameRepository.findById(42L)).thenReturn(Optional.of(game));
            when(gameStatusHistoryRepository.findByGameIdOrderByCreatedAtDesc(42L))
                    .thenReturn(List.of(row));
            when(userRepository.findAllById(eq(Set.of(9L)))).thenReturn(List.of(u));

            AdminGameDetailResponse resp = adminGameService.getGameDetail(42L);

            assertThat(resp.getId()).isEqualTo(42L);
            assertThat(resp.getStatus()).isEqualTo("FINAL");
            assertThat(resp.getHomeScore()).isEqualTo(28);
            assertThat(resp.getNotes()).isEqualTo("Ref review pending");
            assertThat(resp.getIsForfeit()).isFalse();

            List<AdminGameStatusHistoryEntry> hist = resp.getStatusHistory();
            assertThat(hist).hasSize(1);
            assertThat(hist.get(0).getFrom()).isEqualTo("LIVE");
            assertThat(hist.get(0).getTo()).isEqualTo("FINAL");
            assertThat(hist.get(0).getChangedByUserId()).isEqualTo(9L);
            assertThat(hist.get(0).getChangedByName()).isEqualTo("Taylor Kim");
            assertThat(hist.get(0).getReason()).isEqualTo("time expired");
        }

        @Test
        @DisplayName("throws 404 when game missing")
        void shouldThrow404WhenMissing() {
            when(gameRepository.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> adminGameService.getGameDetail(999L))
                    .isInstanceOf(ResponseStatusException.class)
                    .matches(ex -> ((ResponseStatusException) ex).getStatusCode() == HttpStatus.NOT_FOUND);
        }

        @Test
        @DisplayName("returns empty timeline when no history rows exist")
        void shouldReturnEmptyTimeline() {
            Team home = buildTeam(1L, "A");
            Team away = buildTeam(2L, "B");
            Game game = Game.builder().homeTeam(home).awayTeam(away).build();
            game.setId(10L);
            when(gameRepository.findById(10L)).thenReturn(Optional.of(game));
            when(gameStatusHistoryRepository.findByGameIdOrderByCreatedAtDesc(10L))
                    .thenReturn(List.of());

            AdminGameDetailResponse resp = adminGameService.getGameDetail(10L);

            assertThat(resp.getStatusHistory()).isEmpty();
            verify(userRepository, never()).findAllById(any());
        }
    }

    // ─── patchGame() — A.9 / #731 partial update ───

    @Nested
    @DisplayName("patchGame()")
    class PatchGame {

        private Game seedGame(Long id, Long eventId) {
            Team home = buildTeam(1L, "Lions");
            Team away = buildTeam(2L, "Eagles");
            TournamentEvent event = TournamentEvent.builder().id(eventId).build();
            Game g = Game.builder()
                    .homeTeam(home).awayTeam(away)
                    .type("7v7").status("SCHEDULED")
                    .event(event)
                    .startTime(LocalDateTime.of(2026, 6, 27, 10, 0))
                    .roundLabel("Qualifier 1").gameNumber(3)
                    .notes("original").build();
            g.setId(id);
            return g;
        }

        @Test
        @DisplayName("updates only roundLabel and emits GAME_PATCHED audit with previous snapshot")
        void shouldPatchRoundLabelOnly() {
            Game game = seedGame(42L, 10L);
            when(gameRepository.findById(42L)).thenReturn(Optional.of(game));
            when(gameRepository.save(any(Game.class))).thenAnswer(inv -> inv.getArgument(0));
            when(gameRepository.findByEventIdAndRoundLabelAndGameNumber(10L, "Semifinal A", 3))
                    .thenReturn(Optional.empty());
            when(gameStatusHistoryRepository.findByGameIdOrderByCreatedAtDesc(42L))
                    .thenReturn(List.of());

            AdminGamePatchRequest req = AdminGamePatchRequest.builder()
                    .roundLabel("Semifinal A").build();

            AdminGameDetailResponse resp = adminGameService.patchGame(42L, req, 99L);

            assertThat(resp.getRoundLabel()).isEqualTo("Semifinal A");
            ArgumentCaptor<Map<String, Object>> snap = ArgumentCaptor.forClass(Map.class);
            verify(auditService).logAction(
                    eq("GAME"), eq(42L), eq("GAME_PATCHED"), eq(99L), snap.capture(), anyString());
            assertThat(snap.getValue()).containsEntry("roundLabel", "Qualifier 1");
            verifyNoInteractions(scheduleConflictService);
            verifyNoInteractions(fieldRepository);
        }

        @Test
        @DisplayName("updates notes; empty string clears the column")
        void shouldClearNotesWhenEmptyString() {
            Game game = seedGame(42L, 10L);
            when(gameRepository.findById(42L)).thenReturn(Optional.of(game));
            when(gameRepository.save(any(Game.class))).thenAnswer(inv -> inv.getArgument(0));
            when(gameStatusHistoryRepository.findByGameIdOrderByCreatedAtDesc(42L))
                    .thenReturn(List.of());

            AdminGamePatchRequest req = AdminGamePatchRequest.builder().notes("").build();

            AdminGameDetailResponse resp = adminGameService.patchGame(42L, req, 99L);

            assertThat(resp.getNotes()).isNull();
            assertThat(game.getNotes()).isNull();
        }

        @Test
        @DisplayName("startTime change with conflict returns 409")
        void shouldReturn409OnScheduleConflict() {
            Game game = seedGame(42L, 10L);
            Field field = Field.builder().name("Field A").build();
            field.setId(5L);
            game.setFieldEntity(field);

            when(gameRepository.findById(42L)).thenReturn(Optional.of(game));
            when(scheduleConflictService.findConflictsForCandidate(
                    eq(10L), eq(5L), any(LocalDateTime.class),
                    eq(ScheduleConflictService.DEFAULT_GAME_DURATION_MINUTES), eq(42L)))
                    .thenReturn(List.of(new ScheduleConflict(
                            -1L, 77L, 5L,
                            LocalDateTime.of(2026, 6, 27, 11, 0),
                            LocalDateTime.of(2026, 6, 27, 12, 0))));

            AdminGamePatchRequest req = AdminGamePatchRequest.builder()
                    .startTime(LocalDateTime.of(2026, 6, 27, 11, 0)).build();

            assertThatThrownBy(() -> adminGameService.patchGame(42L, req, 99L))
                    .isInstanceOf(ResponseStatusException.class)
                    .matches(ex -> ((ResponseStatusException) ex).getStatusCode() == HttpStatus.CONFLICT);
            verify(gameRepository, never()).save(any());
        }

        @Test
        @DisplayName("duplicate (roundLabel, gameNumber) triple returns 409")
        void shouldReturn409OnDuplicateRoundNumber() {
            Game game = seedGame(42L, 10L);
            Game other = seedGame(77L, 10L);

            when(gameRepository.findById(42L)).thenReturn(Optional.of(game));
            when(gameRepository.findByEventIdAndRoundLabelAndGameNumber(10L, "Qualifier 1", 7))
                    .thenReturn(Optional.of(other));

            AdminGamePatchRequest req = AdminGamePatchRequest.builder().gameNumber(7).build();

            assertThatThrownBy(() -> adminGameService.patchGame(42L, req, 99L))
                    .isInstanceOf(ResponseStatusException.class)
                    .matches(ex -> ((ResponseStatusException) ex).getStatusCode() == HttpStatus.CONFLICT);
            verify(gameRepository, never()).save(any());
        }

        @Test
        @DisplayName("fieldId change loads Field entity and rejects invalid id with 400")
        void shouldReturn400WhenFieldMissing() {
            Game game = seedGame(42L, 10L);
            Field currentField = Field.builder().name("Field A").build();
            currentField.setId(5L);
            game.setFieldEntity(currentField);

            when(gameRepository.findById(42L)).thenReturn(Optional.of(game));
            when(scheduleConflictService.findConflictsForCandidate(
                    anyLong(), eq(99L), any(LocalDateTime.class), anyInt(), eq(42L)))
                    .thenReturn(List.of());
            when(fieldRepository.findById(99L)).thenReturn(Optional.empty());

            AdminGamePatchRequest req = AdminGamePatchRequest.builder().fieldId(99L).build();

            assertThatThrownBy(() -> adminGameService.patchGame(42L, req, 99L))
                    .isInstanceOf(ResponseStatusException.class)
                    .matches(ex -> ((ResponseStatusException) ex).getStatusCode() == HttpStatus.BAD_REQUEST);
        }

        @Test
        @DisplayName("fieldId change loads Field entity and syncs freeform field name")
        void shouldLoadFieldEntityAndSyncName() {
            Game game = seedGame(42L, 10L);
            Field oldField = Field.builder().name("Field A").build();
            oldField.setId(5L);
            game.setFieldEntity(oldField);
            game.setField("Field A");

            Field newField = Field.builder().name("Field B").build();
            newField.setId(6L);

            when(gameRepository.findById(42L)).thenReturn(Optional.of(game));
            when(scheduleConflictService.findConflictsForCandidate(
                    anyLong(), eq(6L), any(LocalDateTime.class), anyInt(), eq(42L)))
                    .thenReturn(List.of());
            when(fieldRepository.findById(6L)).thenReturn(Optional.of(newField));
            when(gameRepository.save(any(Game.class))).thenAnswer(inv -> inv.getArgument(0));
            when(gameStatusHistoryRepository.findByGameIdOrderByCreatedAtDesc(42L))
                    .thenReturn(List.of());

            AdminGamePatchRequest req = AdminGamePatchRequest.builder().fieldId(6L).build();
            AdminGameDetailResponse resp = adminGameService.patchGame(42L, req, 99L);

            assertThat(resp.getField()).isEqualTo("Field B");
            assertThat(game.getFieldEntity().getId()).isEqualTo(6L);
            verify(auditService).logAction(
                    eq("GAME"), eq(42L), eq("GAME_PATCHED"), eq(99L), any(), anyString());
        }

        @Test
        @DisplayName("throws 404 when game missing")
        void shouldReturn404WhenMissing() {
            when(gameRepository.findById(999L)).thenReturn(Optional.empty());
            assertThatThrownBy(() -> adminGameService.patchGame(
                    999L, AdminGamePatchRequest.builder().build(), 1L))
                    .isInstanceOf(ResponseStatusException.class)
                    .matches(ex -> ((ResponseStatusException) ex).getStatusCode() == HttpStatus.NOT_FOUND);
        }
    }
}
