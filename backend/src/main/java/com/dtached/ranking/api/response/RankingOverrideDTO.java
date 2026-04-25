package com.dtached.ranking.api.response;

import com.dtached.ranking.domain.enums.RankingScopeType;
import com.dtached.ranking.domain.enums.RankingSubjectType;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * Admin-facing view of a {@link com.dtached.ranking.domain.entity.RankingOverride}.
 * The override audit feed surfaces this so reviewers see rank, reason, and who
 * issued it at a glance. Plan F.6 — #767.
 */
@Data
@Builder
public class RankingOverrideDTO {
    private Long id;
    private RankingScopeType scopeType;
    private String scopeRef;
    private Integer season;
    private RankingSubjectType subjectType;
    private Long subjectId;
    private Integer overrideRank;
    private String reason;
    private Long createdBy;
    private LocalDateTime createdAt;
}
