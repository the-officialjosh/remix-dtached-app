package com.dtached.event.api.response;

import com.dtached.event.domain.enums.BracketType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Transport representation of a {@link com.dtached.event.domain.entity.Bracket} plus its nodes.
 *
 * <p>References issue #765 — Tournament v2 B.9 (double-elim bracket generator).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BracketResponseDTO {

    private Long id;
    private Long eventId;
    private BracketType bracketType;
    private List<BracketNodeResponseDTO> nodes;
}
