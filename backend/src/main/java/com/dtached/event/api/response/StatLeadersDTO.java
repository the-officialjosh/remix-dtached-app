package com.dtached.event.api.response;

import lombok.*;

import java.util.List;

/**
 * One stat's leaderboard for an event.
 *
 * <p>References issue #781 — Tournament v2 E.8.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StatLeadersDTO {
    private Long statDefinitionId;
    private String statCode;
    private String statLabel;
    private String side;
    private String sportFormat;
    private List<StatLeaderEntryDTO> leaders;
}
