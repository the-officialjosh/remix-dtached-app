package com.dtached.event.application.service;

import com.dtached.audit.application.service.AuditService;
import com.dtached.event.api.request.StaffGameScoreRequest;
import com.dtached.event.api.response.PublicGameResponse;
import com.dtached.event.domain.entity.Game;
import com.dtached.event.domain.entity.GameStatusHistory;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.event.domain.entity.StaffScoreIdempotency;
import com.dtached.event.domain.enums.GameStatus;
import com.dtached.event.domain.event.GameUpdatedEvent;
import com.dtached.event.infrastructure.repository.GameRepository;
import com.dtached.event.infrastructure.repository.GameStatusHistoryRepository;
import com.dtached.event.infrastructure.repository.StaffScoreIdempotencyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GameScoreServiceTest {

    @Mock
    private GameRepository gameRepository;

    @Mock
    private StaffScoreIdempotencyRepository idempotencyRepository;

    @Mock
    private GameStatusTransitionService transitionService;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @Mock
    private GameStatusHistoryRepository gameStatusHistoryRepository;

    @Mock
    private AuditService auditService;

    @Mock
    private StandingsService standingsService;

    @InjectMocks
    private GameScoreService service;

    private Game game;
    private StaffGameScoreRequest request;

    @BeforeEach
    void setUp() {
        game = new Game();
        game.setId(42L);
        game.setStatus("LIVE");
        game.setHomeScore(0);
        game.setAwayScore(0);

        request = StaffGameScoreRequest.builder()
                .homeScore(14)
                .awayScore(7)
                .period(2)
                .clockSeconds(600)
                .build();
    }

    @Test
    void applyScore_missingGame_returns404() {
        when(gameRepository.findById(42L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.applyScore(42L, request, 1L, null))
                .isInstanceOf(ResponseStatusException.class)
                .hasFieldOrPropertyWithValue("statusCode", HttpStatus.NOT_FOUND);
    }

    @Test
    void applyScore_happyPath_appliesScoreAndPublishesEvent() {
        when(gameRepository.findById(42L)).thenReturn(Optional.of(game));
        when(gameRepository.save(any(Game.class))).thenAnswer(inv -> inv.getArgument(0));

        PublicGameResponse resp = service.applyScore(42L, request, 1L, null);

        assertThat(resp.getHomeScore()).isEqualTo(14);
        assertThat(resp.getAwayScore()).isEqualTo(7);
        assertThat(resp.getPeriod()).isEqualTo(2);
        assertThat(resp.getClockSeconds()).isEqualTo(600);
        assertThat(resp.getLastUpdatedAt()).isNotNull();
        assertThat(resp.getLastScoredAt()).isNotNull();

        ArgumentCaptor<GameUpdatedEvent> captor = ArgumentCaptor.forClass(GameUpdatedEvent.class);
        verify(eventPublisher).publishEvent(captor.capture());
        assertThat(captor.getValue().gameId()).isEqualTo(42L);
        verify(idempotencyRepository, never()).save(any());
    }

    @Test
    void applyScore_noScoreChange_doesNotBumpLastScoredAt() {
        game.setHomeScore(14);
        game.setAwayScore(7);
        when(gameRepository.findById(42L)).thenReturn(Optional.of(game));
        when(gameRepository.save(any(Game.class))).thenAnswer(inv -> inv.getArgument(0));

        PublicGameResponse resp = service.applyScore(42L, request, 1L, null);

        assertThat(resp.getLastUpdatedAt()).isNotNull();
        assertThat(resp.getLastScoredAt()).isNull();
    }

    @Test
    void applyScore_withIdempotencyKey_firstCall_recordsAndApplies() {
        when(gameRepository.findById(42L)).thenReturn(Optional.of(game));
        when(gameRepository.save(any(Game.class))).thenAnswer(inv -> inv.getArgument(0));
        when(idempotencyRepository.findById(any())).thenReturn(Optional.empty());

        service.applyScore(42L, request, 5L, "ref-abc");

        ArgumentCaptor<StaffScoreIdempotency> captor =
                ArgumentCaptor.forClass(StaffScoreIdempotency.class);
        verify(idempotencyRepository).save(captor.capture());
        StaffScoreIdempotency saved = captor.getValue();
        assertThat(saved.getUserId()).isEqualTo(5L);
        assertThat(saved.getKey()).isEqualTo("ref-abc");
        assertThat(saved.getGameId()).isEqualTo(42L);
        assertThat(saved.getRequestHash()).isNotBlank();
        assertThat(saved.getExpiresAt()).isAfter(saved.getCreatedAt());
    }

    @Test
    void applyScore_replayWithMatchingHash_returnsCurrentStateWithoutReapplying() {
        when(gameRepository.findById(42L)).thenReturn(Optional.of(game));
        // Seed existing record whose hash matches the incoming canonical form.
        StaffScoreIdempotency prior = StaffScoreIdempotency.builder()
                .userId(5L).key("ref-abc").gameId(42L)
                .requestHash(canonicalHash(42L, request))
                .build();
        when(idempotencyRepository.findById(any())).thenReturn(Optional.of(prior));

        PublicGameResponse resp = service.applyScore(42L, request, 5L, "ref-abc");

        assertThat(resp.getId()).isEqualTo(42L);
        verify(gameRepository, never()).save(any());
        verify(idempotencyRepository, never()).save(any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void applyScore_replayWithMismatchedHash_throws409() {
        when(gameRepository.findById(42L)).thenReturn(Optional.of(game));
        StaffScoreIdempotency prior = StaffScoreIdempotency.builder()
                .userId(5L).key("ref-abc").gameId(42L)
                .requestHash("deadbeef-wrong-hash")
                .build();
        when(idempotencyRepository.findById(any())).thenReturn(Optional.of(prior));

        assertThatThrownBy(() -> service.applyScore(42L, request, 5L, "ref-abc"))
                .isInstanceOf(ResponseStatusException.class)
                .hasFieldOrPropertyWithValue("statusCode", HttpStatus.CONFLICT);

        verify(gameRepository, never()).save(any());
    }

    @Test
    void applyScore_correctedFinalRefreshesStandingsEvenWhenStatusDoesNotChange() {
        game.setEvent(TournamentEvent.builder().id(5L).build());
        game.setStatus("FINAL");
        request.setStatus("FINAL");
        when(gameRepository.findById(42L)).thenReturn(Optional.of(game));
        when(gameRepository.save(game)).thenReturn(game);
        when(transitionService.transitionTo(game, GameStatus.FINAL, 9L, null)).thenReturn(game);

        service.applyScore(42L, request, 9L, null);

        verify(standingsService).recomputeForEvent(5L);
    }

    @Test
    void applyScore_correctedForfeitWithoutStatusRefreshesStandings() {
        game.setEvent(TournamentEvent.builder().id(5L).build());
        game.setStatus("FORFEIT");
        when(gameRepository.findById(42L)).thenReturn(Optional.of(game));
        when(gameRepository.save(game)).thenReturn(game);

        service.applyScore(42L, request, 9L, null);

        verify(standingsService).recomputeForEvent(5L);
    }

    @Test
    void applyScore_withStatus_delegatesToTransitionService() {
        StaffGameScoreRequest finalizing = StaffGameScoreRequest.builder()
                .homeScore(21).awayScore(14)
                .status("FINAL").reason("Game over")
                .build();

        when(gameRepository.findById(42L)).thenReturn(Optional.of(game));
        when(gameRepository.save(any(Game.class))).thenAnswer(inv -> inv.getArgument(0));
        when(transitionService.transitionTo(any(Game.class), eq(GameStatus.FINAL), eq(9L), eq("Game over")))
                .thenAnswer(inv -> inv.getArgument(0));

        service.applyScore(42L, finalizing, 9L, null);

        verify(transitionService, times(1))
                .transitionTo(any(Game.class), eq(GameStatus.FINAL), eq(9L), eq("Game over"));
    }

    @Test
    void applyScore_withoutStatus_skipsTransitionService() {
        when(gameRepository.findById(42L)).thenReturn(Optional.of(game));
        when(gameRepository.save(any(Game.class))).thenAnswer(inv -> inv.getArgument(0));

        service.applyScore(42L, request, 1L, null);

        verify(transitionService, never()).transitionTo(any(), any(), any(), any());
    }

    @Test
    void applyScore_happyPath_emitsAuditWithScoreDiff() {
        when(gameRepository.findById(42L)).thenReturn(Optional.of(game));
        when(gameRepository.save(any(Game.class))).thenAnswer(inv -> inv.getArgument(0));

        service.applyScore(42L, request, 7L, null);

        ArgumentCaptor<Map<String, Object>> snapshotCaptor = ArgumentCaptor.forClass(Map.class);
        verify(auditService).logAction(
                eq("GAME"),
                eq(42L),
                eq("SCORE_ENTERED"),
                eq(7L),
                snapshotCaptor.capture(),
                any(String.class));

        Map<String, Object> snapshot = snapshotCaptor.getValue();
        assertThat(snapshot).containsKeys("homeScore", "awayScore", "status", "period", "clockSeconds");
        assertThat(snapshot.get("homeScore")).isEqualTo(Map.of("from", "0", "to", "14"));
        assertThat(snapshot.get("awayScore")).isEqualTo(Map.of("from", "0", "to", "7"));
    }

    @Test
    void applyScore_idempotentReplay_doesNotEmitAudit() {
        when(gameRepository.findById(42L)).thenReturn(Optional.of(game));
        StaffScoreIdempotency prior = StaffScoreIdempotency.builder()
                .userId(5L).key("ref-abc").gameId(42L)
                .requestHash(canonicalHash(42L, request))
                .build();
        when(idempotencyRepository.findById(any())).thenReturn(Optional.of(prior));

        service.applyScore(42L, request, 5L, "ref-abc");

        verifyNoInteractions(auditService);
    }

    @Test
    void applyOverride_missingGame_returns404() {
        when(gameRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.applyOverride(99L, request, 1L, "fix"))
                .isInstanceOf(ResponseStatusException.class)
                .hasFieldOrPropertyWithValue("statusCode", HttpStatus.NOT_FOUND);
    }

    @Test
    void applyOverride_appliesScoreAndBypassesTransitionService() {
        StaffGameScoreRequest override = StaffGameScoreRequest.builder()
                .homeScore(28).awayScore(21)
                .status("FINAL")
                .build();
        game.setStatus("CANCELLED"); // transition-service would reject CANCELLED → FINAL
        when(gameRepository.findById(42L)).thenReturn(Optional.of(game));
        when(gameRepository.save(any(Game.class))).thenAnswer(inv -> inv.getArgument(0));

        PublicGameResponse resp = service.applyOverride(42L, override, 3L, "scoresheet corrected");

        assertThat(resp.getHomeScore()).isEqualTo(28);
        assertThat(resp.getAwayScore()).isEqualTo(21);
        assertThat(resp.getStatus()).isEqualTo("FINAL");
        // State machine must never be consulted on admin override.
        verifyNoInteractions(transitionService);
    }

    @Test
    void applyOverride_statusChange_appendsHistoryRow() {
        StaffGameScoreRequest override = StaffGameScoreRequest.builder()
                .homeScore(10).awayScore(10)
                .status("FINAL")
                .build();
        game.setStatus("LIVE");
        when(gameRepository.findById(42L)).thenReturn(Optional.of(game));
        when(gameRepository.save(any(Game.class))).thenAnswer(inv -> inv.getArgument(0));

        service.applyOverride(42L, override, 4L, "official call");

        ArgumentCaptor<GameStatusHistory> historyCaptor =
                ArgumentCaptor.forClass(GameStatusHistory.class);
        verify(gameStatusHistoryRepository).save(historyCaptor.capture());
        GameStatusHistory row = historyCaptor.getValue();
        assertThat(row.getFromStatus()).isEqualTo("LIVE");
        assertThat(row.getToStatus()).isEqualTo("FINAL");
        assertThat(row.getChangedByUserId()).isEqualTo(4L);
        assertThat(row.getReason()).isEqualTo("official call");
    }

    @Test
    void applyOverride_final_recomputesStandings() {
        TournamentEvent event = TournamentEvent.builder().name("D7on7").build();
        event.setId(5L);
        game.setEvent(event);
        game.setStatus("LIVE");
        StaffGameScoreRequest override = StaffGameScoreRequest.builder()
                .homeScore(21).awayScore(14).status("FINAL").build();
        when(gameRepository.findById(42L)).thenReturn(Optional.of(game));
        when(gameRepository.save(any(Game.class))).thenAnswer(inv -> inv.getArgument(0));

        service.applyOverride(42L, override, 1L, "");

        // #974: an admin-entered final score must reach the standings.
        verify(standingsService).recomputeForEvent(5L);
    }

    @Test
    void applyOverride_sameStatus_skipsHistoryRow() {
        StaffGameScoreRequest override = StaffGameScoreRequest.builder()
                .homeScore(10).awayScore(10)
                .status("LIVE")
                .build();
        game.setStatus("LIVE");
        when(gameRepository.findById(42L)).thenReturn(Optional.of(game));
        when(gameRepository.save(any(Game.class))).thenAnswer(inv -> inv.getArgument(0));

        service.applyOverride(42L, override, 4L, null);

        verifyNoInteractions(gameStatusHistoryRepository);
    }

    @Test
    void applyOverride_emitsScoreOverrideAudit() {
        when(gameRepository.findById(42L)).thenReturn(Optional.of(game));
        when(gameRepository.save(any(Game.class))).thenAnswer(inv -> inv.getArgument(0));

        service.applyOverride(42L, request, 8L, "typo fix");

        ArgumentCaptor<Map<String, Object>> snapshotCaptor = ArgumentCaptor.forClass(Map.class);
        verify(auditService).logAction(
                eq("GAME"),
                eq(42L),
                eq("SCORE_OVERRIDE"),
                eq(8L),
                snapshotCaptor.capture(),
                any(String.class));

        Map<String, Object> snapshot = snapshotCaptor.getValue();
        assertThat(snapshot.get("reason")).isEqualTo("typo fix");
        assertThat(snapshot.get("homeScore")).isEqualTo(Map.of("from", "0", "to", "14"));
    }

    @Test
    void applyOverride_skipsIdempotencyTable() {
        when(gameRepository.findById(42L)).thenReturn(Optional.of(game));
        when(gameRepository.save(any(Game.class))).thenAnswer(inv -> inv.getArgument(0));

        service.applyOverride(42L, request, 1L, "reason");

        // Admin override must not record or consult idempotency entries.
        verifyNoInteractions(idempotencyRepository);
    }

    @Test
    void applyScore_periodExceedsFormatMax_returns400() {
        com.dtached.event.domain.entity.EventDivision div = new com.dtached.event.domain.entity.EventDivision();
        div.setPeriodFormat(com.dtached.event.domain.enums.PeriodFormat.TWO_HALVES);
        div.setPeriodDurationSeconds(1200);
        game.setDivision(div);
        when(gameRepository.findById(42L)).thenReturn(Optional.of(game));

        StaffGameScoreRequest bad = StaffGameScoreRequest.builder()
                .homeScore(7).awayScore(7).period(3).build();

        assertThatThrownBy(() -> service.applyScore(42L, bad, 1L, null))
                .isInstanceOf(ResponseStatusException.class)
                .hasFieldOrPropertyWithValue("statusCode", HttpStatus.BAD_REQUEST);
        verify(gameRepository, never()).save(any());
    }

    @Test
    void applyScore_fourQuarters_allowsPeriod4() {
        com.dtached.event.domain.entity.EventDivision div = new com.dtached.event.domain.entity.EventDivision();
        div.setPeriodFormat(com.dtached.event.domain.enums.PeriodFormat.FOUR_QUARTERS);
        div.setPeriodDurationSeconds(600);
        game.setDivision(div);
        when(gameRepository.findById(42L)).thenReturn(Optional.of(game));
        when(gameRepository.save(any(Game.class))).thenAnswer(inv -> inv.getArgument(0));

        StaffGameScoreRequest q4 = StaffGameScoreRequest.builder()
                .homeScore(21).awayScore(14).period(4).build();

        PublicGameResponse resp = service.applyScore(42L, q4, 1L, null);
        assertThat(resp.getPeriod()).isEqualTo(4);
        assertThat(resp.getPeriodFormat()).isEqualTo("FOUR_QUARTERS");
        assertThat(resp.getMaxPeriods()).isEqualTo(4);
        assertThat(resp.getPeriodDurationSeconds()).isEqualTo(600);
    }

    @Test
    void applyScore_possessionMatchingHomeTeam_applies() {
        com.dtached.team.domain.entity.Team home = new com.dtached.team.domain.entity.Team();
        home.setId(100L);
        com.dtached.team.domain.entity.Team away = new com.dtached.team.domain.entity.Team();
        away.setId(200L);
        game.setHomeTeam(home);
        game.setAwayTeam(away);
        when(gameRepository.findById(42L)).thenReturn(Optional.of(game));
        when(gameRepository.save(any(Game.class))).thenAnswer(inv -> inv.getArgument(0));

        StaffGameScoreRequest req = StaffGameScoreRequest.builder()
                .homeScore(7).awayScore(0).possessionTeamId(100L).build();

        PublicGameResponse resp = service.applyScore(42L, req, 1L, null);
        assertThat(resp.getPossessionTeamId()).isEqualTo(100L);
        assertThat(game.getPossessionTeamId()).isEqualTo(100L);
    }

    @Test
    void applyScore_possessionNotOnField_returns400() {
        com.dtached.team.domain.entity.Team home = new com.dtached.team.domain.entity.Team();
        home.setId(100L);
        com.dtached.team.domain.entity.Team away = new com.dtached.team.domain.entity.Team();
        away.setId(200L);
        game.setHomeTeam(home);
        game.setAwayTeam(away);
        when(gameRepository.findById(42L)).thenReturn(Optional.of(game));

        StaffGameScoreRequest bad = StaffGameScoreRequest.builder()
                .homeScore(0).awayScore(0).possessionTeamId(999L).build();

        assertThatThrownBy(() -> service.applyScore(42L, bad, 1L, null))
                .isInstanceOf(ResponseStatusException.class)
                .hasFieldOrPropertyWithValue("statusCode", HttpStatus.BAD_REQUEST);
        verify(gameRepository, never()).save(any());
    }

    @Test
    void applyScore_noDivision_skipsPeriodValidation() {
        game.setDivision(null);
        when(gameRepository.findById(42L)).thenReturn(Optional.of(game));
        when(gameRepository.save(any(Game.class))).thenAnswer(inv -> inv.getArgument(0));

        StaffGameScoreRequest req = StaffGameScoreRequest.builder()
                .homeScore(0).awayScore(0).period(5).build();
        PublicGameResponse resp = service.applyScore(42L, req, 1L, null);
        assertThat(resp.getPeriod()).isEqualTo(5);
        assertThat(resp.getPeriodFormat()).isNull();
    }

    // Mirrors the private canonicalization in GameScoreService so replay tests
    // can seed a matching hash without touching the production code.
    private static String canonicalHash(Long gameId, StaffGameScoreRequest req) {
        String canonical = String.join("|",
                String.valueOf(gameId),
                String.valueOf(req.getHomeScore()),
                String.valueOf(req.getAwayScore()),
                String.valueOf(req.getPeriod()),
                String.valueOf(req.getClockSeconds()),
                String.valueOf(req.getPossessionTeamId()),
                String.valueOf(req.getStatus()),
                String.valueOf(req.getReason()));
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(canonical.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(digest);
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
