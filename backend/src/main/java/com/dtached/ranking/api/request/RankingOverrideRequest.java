package com.dtached.ranking.api.request;

import com.dtached.ranking.domain.enums.RankingScopeType;
import com.dtached.ranking.domain.enums.RankingSubjectType;
import jakarta.validation.constraints.*;
import lombok.Data;

/**
 * Body for {@code POST /api/admin/rankings/overrides}. Plan F.6 — #767.
 *
 * <p>{@code reason} is required because every override is audit-logged and the
 * operator's justification is the single most important piece of context a
 * reviewer needs — the number alone doesn't explain why someone bumped a team
 * from #6 to #2.
 */
@Data
public class RankingOverrideRequest {

    @NotNull
    private RankingScopeType scopeType;

    @NotNull
    @Size(max = 128)
    private String scopeRef;

    private Integer season;

    @NotNull
    private RankingSubjectType subjectType;

    @NotNull
    private Long subjectId;

    @NotNull
    @Positive
    private Integer overrideRank;

    @NotBlank
    @Size(max = 1000)
    private String reason;
}
