package com.dtached.event.api.response;

import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PlayerGameStatDTO {
    private Long id;
    private Long gameId;
    private Long playerId;
    private String playerName;
    private Long statDefinitionId;
    private String statCode;
    private String statLabel;
    private Integer value;
    private String notes;
    private LocalDateTime createdAt;
}
