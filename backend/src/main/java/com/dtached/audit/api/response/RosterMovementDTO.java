package com.dtached.audit.api.response;

import com.dtached.audit.domain.entity.RosterMovement;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * DTO for roster movement audit trail entries.
 * The entity is already flat (no JPA relations), but we wrap it
 * for contract consistency and to avoid leaking future columns.
 */
@Data
@Builder
public class RosterMovementDTO {
    private Long id;
    private Long playerId;
    private String playerName;
    private Long teamId;
    private String teamName;
    private String movementType;
    private String source;
    private Long performedByUserId;
    private String performedByName;
    private Long previousTeamId;
    private String previousTeamName;
    private String notes;
    private LocalDateTime createdAt;

    public static RosterMovementDTO from(RosterMovement rm) {
        return RosterMovementDTO.builder()
                .id(rm.getId())
                .playerId(rm.getPlayerId())
                .playerName(rm.getPlayerName())
                .teamId(rm.getTeamId())
                .teamName(rm.getTeamName())
                .movementType(rm.getMovementType())
                .source(rm.getSource())
                .performedByUserId(rm.getPerformedByUserId())
                .performedByName(rm.getPerformedByName())
                .previousTeamId(rm.getPreviousTeamId())
                .previousTeamName(rm.getPreviousTeamName())
                .notes(rm.getNotes())
                .createdAt(rm.getCreatedAt())
                .build();
    }
}
