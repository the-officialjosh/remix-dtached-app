package com.dtached.event.application.service;

import com.dtached.auth.domain.entity.User;
import com.dtached.event.domain.entity.Game;
import com.dtached.event.domain.entity.GamePlay;
import com.dtached.event.domain.enums.PlayType;
import com.dtached.event.application.validation.PlayTypeValidator;
import com.dtached.event.infrastructure.repository.GamePlayRepository;
import com.dtached.team.domain.entity.Team;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Writes and reads the play-by-play log (plan C.9 / #777). Callers are
 * expected to invoke {@link #recordPlay} inside a larger transaction
 * (typically the score mutation) so a play and its score snapshot land
 * atomically. Reads are safe to call on their own.
 *
 * <p>Mutations: intentionally write-only. Corrections (C.11) append a
 * reversal row rather than updating history — preserving the property
 * that a replay of the table reconstructs every score the scoreboard
 * ever showed.
 */
@Service
@RequiredArgsConstructor
public class PlayByPlayService {

    private final GamePlayRepository repository;
    private final PlayTypeValidator playTypeValidator;

    @Transactional
    public GamePlay recordPlay(Game game,
                               Team team,
                               PlayType playType,
                               String description,
                               int homeScoreAfter,
                               int awayScoreAfter,
                               User createdBy) {
        playTypeValidator.requireValid(playType, game);
        GamePlay play = GamePlay.builder()
                .game(game)
                .team(team)
                .playType(playType)
                .description(description)
                .period(game.getPeriod() != null ? game.getPeriod() : 1)
                .clockSeconds(game.getClockSeconds() != null ? game.getClockSeconds() : 0)
                .homeScoreAfter(homeScoreAfter)
                .awayScoreAfter(awayScoreAfter)
                .createdByUser(createdBy)
                .build();
        return repository.save(play);
    }

    @Transactional(readOnly = true)
    public List<GamePlay> listForGame(Long gameId) {
        return repository.findByGameIdOrderByCreatedAtAsc(gameId);
    }

    @Transactional(readOnly = true)
    public List<GamePlay> listForPeriod(Long gameId, int period) {
        return repository.findByGameIdAndPeriodOrderByCreatedAtDesc(gameId, period);
    }
}
