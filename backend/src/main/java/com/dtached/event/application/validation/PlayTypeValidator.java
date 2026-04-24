package com.dtached.event.application.validation;

import com.dtached.event.domain.entity.Game;
import com.dtached.event.domain.enums.PlayType;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/**
 * Rejects play types that aren't legal for the game's format (plan
 * C.10 / #782). Game {@code type} drives the check — "7v7" is the
 * canonical string used by existing rows; "5v5" maps to the girls-flag
 * ruleset. Games without a type default to 7v7 so the validator never
 * accidentally passes a 5v5-only play through on a legacy fixture.
 */
@Component
public class PlayTypeValidator {

    private static final String FORMAT_5V5 = "5v5";

    public boolean isValid(PlayType playType, Game game) {
        if (playType == null) {
            return false;
        }
        if (isFiveVFive(game)) {
            return playType.isValidFor5v5();
        }
        return playType.isValidFor7v7();
    }

    public void requireValid(PlayType playType, Game game) {
        if (!isValid(playType, game)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Play type " + playType + " is not valid for format "
                            + (game != null ? game.getType() : "null"));
        }
    }

    private boolean isFiveVFive(Game game) {
        return game != null
                && game.getType() != null
                && FORMAT_5V5.equalsIgnoreCase(game.getType().trim());
    }
}
