package com.dtached.event.api.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Transport representation of a single {@link com.dtached.event.domain.entity.BracketNode}.
 *
 * <p>References issue #765 — Tournament v2 B.9 (double-elim bracket generator).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BracketNodeResponseDTO {

    private Long id;
    private Integer nodeNumber;
    private Integer round;
    private Integer positionInRound;
    private Long homeTeamId;
    private Long awayTeamId;
    private Integer seedHome;
    private Integer seedAway;
    private Long winnerAdvancesToNodeId;
    private Long loserAdvancesToNodeId;
}
