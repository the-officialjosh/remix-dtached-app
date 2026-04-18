package com.dtached.admin.api.controller;

import com.dtached.audit.api.response.ActivityFeedItemDTO;
import com.dtached.admin.api.response.DashboardStatsDTO;
import com.dtached.admin.application.service.AdminDashboardService;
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
