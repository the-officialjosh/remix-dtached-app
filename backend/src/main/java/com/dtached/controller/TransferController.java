package com.dtached.controller;

import com.dtached.model.Player;
import com.dtached.model.TeamRequest;
import com.dtached.model.User;
import com.dtached.repository.PlayerRepository;
import com.dtached.repository.UserRepository;
import com.dtached.service.TransferService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/transfers")
@RequiredArgsConstructor
public class TransferController {

    private final TransferService transferService;
    private final UserRepository userRepository;
    private final PlayerRepository playerRepository;

    /** Player submits transfer request with team tag */
    @PostMapping
    public ResponseEntity<?> requestTransfer(@RequestBody Map<String, String> body, Authentication auth) {
        String teamTag = body.get("teamTag");
        if (teamTag == null || teamTag.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Team tag is required"));
        }

        User user = userRepository.findByEmail(auth.getName())
                .orElseThrow(() -> new RuntimeException("User not found"));
        Player player = playerRepository.findFirstByUserId(user.getId())
                .orElseThrow(() -> new RuntimeException("No player profile"));

        TeamRequest request = transferService.requestTransfer(player.getId(), teamTag);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                "message", "Transfer request submitted. Awaiting admin approval.",
                "id", request.getId(),
                "targetTeam", request.getTeam().getName()
        ));
    }
}
