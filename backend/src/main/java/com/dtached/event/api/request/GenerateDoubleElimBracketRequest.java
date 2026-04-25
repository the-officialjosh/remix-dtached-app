package com.dtached.event.api.request;

import jakarta.validation.constraints.NotEmpty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Request payload for generating a DOUBLE_ELIM bracket.
 *
 * <p>References issue #765 — Tournament v2 B.9.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class GenerateDoubleElimBracketRequest {

    @NotEmpty(message = "seededTeamIds must not be empty")
    private List<Long> seededTeamIds;
}
