package com.dtached.team.api.controller;

import com.dtached.player.domain.entity.Player;
import com.dtached.team.domain.entity.TeamRequest;
import com.dtached.team.application.service.TransferService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import com.dtached.team.domain.entity.Team;

@RestController
@RequestMapping("/api/transfers")
@RequiredArgsConstructor
public class TransferController {

    private final TransferService transferService;

    /** Player submits transfer request with team tag */
    @PostMapping
    public ResponseEntity<?> requestTransfer(@RequestBody Map<String, String> body, Authentication auth) {
        String teamTag = body.get("teamTag");
        if (teamTag == null || teamTag.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Team tag is required"));
        }

        Player player = transferService.getPlayerByEmail(auth.getName());

        TeamRequest request = transferService.requestTransfer(player.getId(), teamTag);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                "message", "Transfer request submitted. Awaiting admin approval.",
                "id", request.getId(),
                "targetTeam", request.getTeam().getName()
        ));
    }
}
