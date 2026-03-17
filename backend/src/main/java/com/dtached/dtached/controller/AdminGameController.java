package com.dtached.dtached.controller;

import com.dtached.dtached.dto.GameDTO;
import com.dtached.dtached.service.AdminService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminGameController {

    private final AdminService adminService;

    @GetMapping("/games")
    public ResponseEntity<List<GameDTO>> getAllGames() {
        return ResponseEntity.ok(adminService.getAllGames());
    }

    @PostMapping("/games")
    public ResponseEntity<GameDTO> createGame(@RequestBody GameDTO data) {
        return ResponseEntity.ok(adminService.createOrUpdateGame(data));
    }

    @PostMapping("/stats/update")
    public ResponseEntity<Map<String, String>> updateStats(@RequestBody Map<String, Object> body) {
        Long playerId = Long.valueOf(body.get("playerId").toString());
        @SuppressWarnings("unchecked")
        Map<String, Integer> stats = (Map<String, Integer>) body.get("stats");
        adminService.updatePlayerStats(playerId, stats);
        return ResponseEntity.ok(Map.of("message", "Stats updated"));
    }
}
