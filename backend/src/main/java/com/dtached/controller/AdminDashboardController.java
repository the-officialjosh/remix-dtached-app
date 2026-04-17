package com.dtached.controller;

import com.dtached.dto.ActivityFeedItemDTO;
import com.dtached.dto.DashboardStatsDTO;
import com.dtached.service.AdminDashboardService;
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

    private final AdminDashboardService adminDashboardService;

    @GetMapping("/dashboard")
    public ResponseEntity<DashboardStatsDTO> getDashboard() {
        return ResponseEntity.ok(adminDashboardService.getDashboardStats());
    }

    @GetMapping("/recent-activity")
    public ResponseEntity<List<ActivityFeedItemDTO>> getRecentActivity() {
        return ResponseEntity.ok(adminDashboardService.getRecentActivity());
    }
}
