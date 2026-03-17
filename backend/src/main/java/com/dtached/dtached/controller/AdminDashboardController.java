package com.dtached.dtached.controller;

import com.dtached.dtached.dto.ActivityFeedItemDTO;
import com.dtached.dtached.dto.DashboardStatsDTO;
import com.dtached.dtached.repository.UserRepository;
import com.dtached.dtached.service.AdminService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminDashboardController {

    private final AdminService adminService;
    private final UserRepository userRepository;

    @GetMapping("/dashboard")
    public ResponseEntity<DashboardStatsDTO> getDashboard() {
        return ResponseEntity.ok(adminService.getDashboardStats());
    }

    @GetMapping("/recent-activity")
    public ResponseEntity<List<ActivityFeedItemDTO>> getRecentActivity() {
        var recentUsers = userRepository.findTop10ByOrderByCreatedAtDesc();
        var feed = recentUsers.stream().map(u -> ActivityFeedItemDTO.builder()
                .type("registration")
                .name(((u.getFirstName() != null ? u.getFirstName() : "") + " " + (u.getLastName() != null ? u.getLastName() : "")).trim())
                .email(u.getEmail())
                .role(u.getRole() != null ? u.getRole().name() : "UNSET")
                .createdAt(u.getCreatedAt())
                .build()
        ).toList();
        return ResponseEntity.ok(feed);
    }
}
