package com.dtached.dtached.dto;

import com.dtached.dtached.model.PlayerInterest;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * DTO for mutual-match / player-interest records in admin view.
 * Flattens nested Player and Team entities.
 */
@Data
@Builder
public class PlayerInterestDTO {
    private Long id;
    private String direction;
    private String status;
    private LocalDateTime createdAt;

    // Flattened player
    private Long playerId;
    private String playerName;
    private String playerPosition;

    // Flattened team
    private Long teamId;
    private String teamName;

    public static PlayerInterestDTO from(PlayerInterest pi) {
        var b = PlayerInterestDTO.builder()
                .id(pi.getId())
                .direction(pi.getDirection())
                .status(pi.getStatus())
                .createdAt(pi.getCreatedAt());

        if (pi.getPlayer() != null) {
            var p = pi.getPlayer();
            b.playerId(p.getId())
             .playerName((p.getFirstName() != null ? p.getFirstName() : "") + " " + (p.getLastName() != null ? p.getLastName() : ""))
             .playerPosition(p.getPosition());
        }
        if (pi.getTeam() != null) {
            b.teamId(pi.getTeam().getId())
             .teamName(pi.getTeam().getName());
        }
        return b.build();
    }
}
