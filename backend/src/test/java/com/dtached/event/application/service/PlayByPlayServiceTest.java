package com.dtached.event.application.service;

import com.dtached.auth.domain.entity.User;
import com.dtached.event.domain.entity.Game;
import com.dtached.event.domain.entity.GamePlay;
import com.dtached.event.domain.enums.PlayType;
import com.dtached.event.application.validation.PlayTypeValidator;
import com.dtached.event.infrastructure.repository.GamePlayRepository;
import com.dtached.team.domain.entity.Team;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PlayByPlayServiceTest {

    @Mock private GamePlayRepository repository;
    @Spy private PlayTypeValidator playTypeValidator = new PlayTypeValidator();

    @InjectMocks private PlayByPlayService service;

    @Test
    void recordPlay_capturesPeriodAndClockFromGame() {
        User scorer = new User();
        scorer.setId(1L);
        Team team = new Team();
        team.setId(10L);
        Game game = new Game();
        game.setId(42L);
        game.setType("7v7");
        game.setPeriod(2);
        game.setClockSeconds(780);
        when(repository.save(any(GamePlay.class))).thenAnswer(inv -> inv.getArgument(0));

        service.recordPlay(game, team, PlayType.TD, "Touchdown #7", 7, 0, scorer);

        ArgumentCaptor<GamePlay> captor = ArgumentCaptor.forClass(GamePlay.class);
        verify(repository).save(captor.capture());
        GamePlay saved = captor.getValue();
        assertThat(saved.getPeriod()).isEqualTo(2);
        assertThat(saved.getClockSeconds()).isEqualTo(780);
        assertThat(saved.getPlayType()).isEqualTo(PlayType.TD);
        assertThat(saved.getHomeScoreAfter()).isEqualTo(7);
        assertThat(saved.getCreatedByUser()).isEqualTo(scorer);
    }

    @Test
    void recordPlay_rejectsPatIn7v7() {
        User scorer = new User();
        Team team = new Team();
        Game game = new Game();
        game.setType("7v7");

        assertThatThrownBy(() ->
                service.recordPlay(game, team, PlayType.PAT, null, 0, 0, scorer))
                .isInstanceOf(org.springframework.web.server.ResponseStatusException.class);
        verify(repository, never()).save(any());
    }

    @Test
    void recordPlay_defaultsPeriodAndClockWhenGameMissingThem() {
        User scorer = new User();
        Team team = new Team();
        Game game = new Game();
        game.setType("7v7");
        when(repository.save(any(GamePlay.class))).thenAnswer(inv -> inv.getArgument(0));

        service.recordPlay(game, team, PlayType.TIMEOUT, null, 0, 0, scorer);

        ArgumentCaptor<GamePlay> captor = ArgumentCaptor.forClass(GamePlay.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getPeriod()).isEqualTo(1);
        assertThat(captor.getValue().getClockSeconds()).isEqualTo(0);
    }
}
