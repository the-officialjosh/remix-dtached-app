package com.dtached.event.api.response;

import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * A single division grouping inside a {@link PublicStandingsResponseDTO}.
 * {@code divisionId} / {@code divisionName} are nullable for entries that
 * belong to no division. Issue #748 — Tournament v2 B.5.
 */
@Data
@Builder
public class DivisionStandingsDTO {
    private Long divisionId;
    private String divisionName;
    private List<StandingsRowDTO> entries;
}
