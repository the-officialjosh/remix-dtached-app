package com.dtached.dtached.controller;

import com.dtached.dtached.dto.MediaDTO;
import com.dtached.dtached.repository.*;
import com.dtached.dtached.service.StaffService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.stream.Collectors;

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
    public ResponseEntity<?> getDashboard() {
        var map = new LinkedHashMap<String, Object>();
        map.put("totalUsers", userRepository.count());
        map.put("totalTeams", teamRepository.count());
        map.put("totalPlayers", playerRepository.count());
        map.put("totalGames", gameRepository.count());
        map.put("unverifiedPlayers", playerRepository.countByIsVerifiedFalse());
        return ResponseEntity.ok(map);
    }

    /** Read-only player list. */
    @GetMapping("/players")
    public ResponseEntity<?> getPlayers() {
        var players = playerRepository.findAll();
        var list = players.stream().map(p -> {
            var m = new LinkedHashMap<String, Object>();
            m.put("id", p.getId());
            m.put("firstName", p.getFirstName());
            m.put("lastName", p.getLastName());
            m.put("email", p.getUser() != null ? p.getUser().getEmail() : null);
            m.put("position", p.getPosition());
            m.put("number", p.getNumber());
            m.put("isVerified", p.getIsVerified());
            m.put("team", p.getTeam() != null ? p.getTeam().getName() : null);
            m.put("photoUrl", p.getPhotoUrl());
            return m;
        }).collect(Collectors.toList());
        return ResponseEntity.ok(list);
    }

    /** Read-only team list. */
    @GetMapping("/teams")
    public ResponseEntity<?> getTeams() {
        var teams = teamRepository.findAll();
        var list = teams.stream().map(t -> {
            var m = new LinkedHashMap<String, Object>();
            m.put("id", t.getId());
            m.put("name", t.getName());
            m.put("abbreviation", t.getTeamTag());
            m.put("division", t.getDivision());
            m.put("status", t.getStatus());
            m.put("playerCount", t.getPlayers() != null ? t.getPlayers().size() : 0);
            m.put("logoUrl", t.getLogoUrl());
            return m;
        }).collect(Collectors.toList());
        return ResponseEntity.ok(list);
    }

    /** Read-only game list. */
    @GetMapping("/games")
    public ResponseEntity<?> getGames() {
        var games = gameRepository.findAll();
        var list = games.stream().map(g -> {
            var m = new LinkedHashMap<String, Object>();
            m.put("id", g.getId());
            m.put("homeTeam", g.getHomeTeam() != null ? g.getHomeTeam().getName() : null);
            m.put("awayTeam", g.getAwayTeam() != null ? g.getAwayTeam().getName() : null);
            m.put("homeScore", g.getHomeScore());
            m.put("awayScore", g.getAwayScore());
            m.put("status", g.getStatus());
            m.put("gameDate", g.getStartTime());
            return m;
        }).collect(Collectors.toList());
        return ResponseEntity.ok(list);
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
    public ResponseEntity<?> getCoachApplications() {
        var apps = coachApplicationRepository.findAll();
        var list = apps.stream().map(a -> {
            var m = new LinkedHashMap<String, Object>();
            m.put("id", a.getId());
            m.put("fullName", a.getFullName());
            m.put("email", a.getEmail());
            m.put("teamName", a.getTeamName());
            m.put("status", a.getStatus());
            m.put("createdAt", a.getCreatedAt());
            return m;
        }).collect(Collectors.toList());
        return ResponseEntity.ok(list);
    }

    /** Recent user registrations (latest 10). */
    @GetMapping("/recent-activity")
    public ResponseEntity<?> getRecentActivity() {
        var users = userRepository.findTop10ByOrderByCreatedAtDesc();
        var list = users.stream().map(u -> {
            var m = new LinkedHashMap<String, Object>();
            m.put("name", (u.getFirstName() != null ? u.getFirstName() : "") + " " + (u.getLastName() != null ? u.getLastName() : ""));
            m.put("email", u.getEmail());
            m.put("role", u.getRole() != null ? u.getRole().name() : null);
            m.put("createdAt", u.getCreatedAt());
            return m;
        }).collect(Collectors.toList());
        return ResponseEntity.ok(list);
    }
}
