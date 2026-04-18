package com.dtached.team.api.response;

import com.dtached.team.domain.entity.TeamRequest;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import com.dtached.team.domain.entity.Team;
import com.dtached.player.domain.entity.Player;

/**
 * DTO for team join/transfer requests in admin view.
 * Flattens nested Player and Team entities into safe scalar fields.
 */
@Data
@Builder
public class TeamRequestDTO {
    private Long id;
    private String direction;
    private String status;
    private String requestType;
    private LocalDateTime createdAt;

    // Flattened player info
    private Long playerId;
    private String playerName;
    private String playerPosition;

    // Flattened team info
    private Long teamId;
    private String teamName;

    // Flattened from-team (transfers only)
    private Long fromTeamId;
    private String fromTeamName;

    public static TeamRequestDTO from(TeamRequest r) {
        var b = TeamRequestDTO.builder()
                .id(r.getId())
                .direction(r.getDirection())
                .status(r.getStatus())
                .requestType(r.getRequestType())
                .createdAt(r.getCreatedAt());

        if (r.getPlayer() != null) {
            var p = r.getPlayer();
            b.playerId(p.getId())
             .playerName((p.getFirstName() != null ? p.getFirstName() : "") + " " + (p.getLastName() != null ? p.getLastName() : ""))
             .playerPosition(p.getPosition());
        }
        if (r.getTeam() != null) {
            b.teamId(r.getTeam().getId())
             .teamName(r.getTeam().getName());
        }
        if (r.getFromTeam() != null) {
            b.fromTeamId(r.getFromTeam().getId())
             .fromTeamName(r.getFromTeam().getName());
        }
        return b.build();
    }
}
