package com.dtached.team.api.controller;

import com.dtached.player.domain.entity.Player;
import com.dtached.team.api.request.RequestTransferRequest;
import com.dtached.team.domain.entity.TeamRequest;
import com.dtached.team.application.service.TransferService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/transfers")
@RequiredArgsConstructor
public class TransferController {

    private final TransferService transferService;

    /** Player submits transfer request with team tag */
    @PostMapping
    @PreAuthorize("hasRole('PLAYER')")
    public ResponseEntity<?> requestTransfer(
            @Valid @RequestBody RequestTransferRequest data,
            Authentication auth
    ) {
        Player player = transferService.getPlayerByEmail(auth.getName());
        TeamRequest request = transferService.requestTransfer(player.getId(), data.getTeamTag());
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                "message", "Transfer request submitted. Awaiting admin approval.",
                "id", request.getId(),
                "targetTeam", request.getTeam().getName()
        ));
    }
}
