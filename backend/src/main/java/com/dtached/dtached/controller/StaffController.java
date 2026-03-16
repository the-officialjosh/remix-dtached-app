package com.dtached.dtached.controller;

import com.dtached.dtached.dto.*;
import com.dtached.dtached.mapper.StaffMapper;
import com.dtached.dtached.repository.*;
import com.dtached.dtached.service.StaffService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/staff")
@PreAuthorize("hasAnyRole('ADMIN', 'STAFF', 'COACH', 'TEAM_MANAGER')")
@RequiredArgsConstructor
public class StaffController {

    private final StaffService staffService;
    private final UserRepository userRepository;
    private final TeamRepository teamRepository;
    private final PlayerRepository playerRepository;
    private final GameRepository gameRepository;
    private final CoachApplicationRepository coachApplicationRepository;
    private final StaffMapper staffMapper;

    // ─── Existing Endpoints ───

    @PutMapping("/games/{id}/livestream")
    public ResponseEntity<Map<String, String>> updateLivestream(
            @PathVariable Long id,
            @RequestBody Map<String, Object> data
    ) {
        staffService.updateLivestream(id, data);
        return ResponseEntity.ok(Map.of("message", "Livestream updated"));
    }

    @PostMapping("/media")
    public ResponseEntity<MediaDTO> uploadMedia(
            Authentication auth,
            @RequestBody Map<String, Object> data
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(staffService.uploadMedia(auth.getName(), data));
    }

    // ─── Staff Dashboard Read-Only Endpoints ───

    /** Overview stats for the staff dashboard. */
    @GetMapping("/dashboard")
    public ResponseEntity<StaffDashboardDTO> getDashboard() {
        return ResponseEntity.ok(StaffDashboardDTO.builder()
                .totalUsers(userRepository.count())
                .totalTeams(teamRepository.count())
                .totalPlayers(playerRepository.count())
                .totalGames(gameRepository.count())
                .unverifiedPlayers(playerRepository.countByIsVerifiedFalse())
                .build());
    }

    /** Read-only player list. */
    @GetMapping("/players")
    public ResponseEntity<List<StaffPlayerDTO>> getPlayers() {
        return ResponseEntity.ok(staffMapper.toStaffPlayerDTOList(playerRepository.findAll()));
    }

    /** Read-only team list. */
    @GetMapping("/teams")
    public ResponseEntity<List<StaffTeamDTO>> getTeams() {
        return ResponseEntity.ok(staffMapper.toStaffTeamDTOList(teamRepository.findAll()));
    }

    /** Read-only game list. */
    @GetMapping("/games")
    public ResponseEntity<List<StaffGameDTO>> getGames() {
        return ResponseEntity.ok(staffMapper.toStaffGameDTOList(gameRepository.findAll()));
    }

    // ─── Staff Actions (limited write access) ───

    /** Verify a player — staff can confirm player identity. */
    @PutMapping("/players/{id}/verify")
    public ResponseEntity<?> verifyPlayer(@PathVariable Long id) {
        var player = playerRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Player not found"));
        player.setIsVerified(true);
        playerRepository.save(player);
        return ResponseEntity.ok(Map.of("message", "Player verified"));
    }

    /** View pending coach applications (read-only). */
    @GetMapping("/coach-applications")
    public ResponseEntity<List<StaffCoachAppDTO>> getCoachApplications() {
        return ResponseEntity.ok(staffMapper.toStaffCoachAppDTOList(coachApplicationRepository.findAll()));
    }

    /** Recent user registrations (latest 10). */
    @GetMapping("/recent-activity")
    public ResponseEntity<List<StaffRecentUserDTO>> getRecentActivity() {
        return ResponseEntity.ok(staffMapper.toStaffRecentUserDTOList(userRepository.findTop10ByOrderByCreatedAtDesc()));
    }
}
