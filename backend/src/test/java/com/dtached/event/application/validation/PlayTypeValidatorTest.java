package com.dtached.event.application.validation;

import com.dtached.event.domain.entity.Game;
import com.dtached.event.domain.enums.PlayType;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PlayTypeValidatorTest {

    private final PlayTypeValidator validator = new PlayTypeValidator();

    @Test
    void sevenVSeven_rejectsPat() {
        Game game = new Game();
        game.setType("7v7");
        assertThat(validator.isValid(PlayType.PAT, game)).isFalse();
        assertThatThrownBy(() -> validator.requireValid(PlayType.PAT, game))
                .isInstanceOf(ResponseStatusException.class)
                .hasFieldOrPropertyWithValue("statusCode", HttpStatus.BAD_REQUEST);
    }

    @Test
    void sevenVSeven_allowsTwoPoint() {
        Game game = new Game();
        game.setType("7v7");
        assertThat(validator.isValid(PlayType.TWO_POINT, game)).isTrue();
    }

    @Test
    void fiveVFive_rejectsTwoPoint() {
        Game game = new Game();
        game.setType("5v5");
        assertThat(validator.isValid(PlayType.TWO_POINT, game)).isFalse();
    }

    @Test
    void fiveVFive_allowsPat() {
        Game game = new Game();
        game.setType("5v5");
        assertThat(validator.isValid(PlayType.PAT, game)).isTrue();
    }

    @Test
    void nullType_defaultsTo7v7() {
        Game game = new Game();
        game.setType(null);
        // 7v7 rules — TWO_POINT allowed, PAT rejected
        assertThat(validator.isValid(PlayType.TWO_POINT, game)).isTrue();
        assertThat(validator.isValid(PlayType.PAT, game)).isFalse();
    }

    @Test
    void sharedTypes_allowedInBothFormats() {
        Game seven = new Game(); seven.setType("7v7");
        Game five = new Game(); five.setType("5v5");
        for (PlayType shared : new PlayType[]{
                PlayType.TD, PlayType.SAFETY, PlayType.INT, PlayType.SACK,
                PlayType.FLAG_PULL, PlayType.PENALTY, PlayType.TIMEOUT,
                PlayType.HALFTIME, PlayType.FINAL}) {
            assertThat(validator.isValid(shared, seven)).as(shared + " in 7v7").isTrue();
            assertThat(validator.isValid(shared, five)).as(shared + " in 5v5").isTrue();
        }
    }

    @Test
    void pointValues_matchSpec() {
        assertThat(PlayType.TD.getPointValue()).isEqualTo(6);
        assertThat(PlayType.TWO_POINT.getPointValue()).isEqualTo(2);
        assertThat(PlayType.PAT.getPointValue()).isEqualTo(1);
        assertThat(PlayType.SAFETY.getPointValue()).isEqualTo(2);
        assertThat(PlayType.FLAG_PULL.getPointValue()).isZero();
    }
}
