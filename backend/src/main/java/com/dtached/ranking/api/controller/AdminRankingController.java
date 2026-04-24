package com.dtached.ranking.api.controller;

import com.dtached.ranking.api.request.ComputeRankingRequest;
import com.dtached.ranking.application.service.RankingComputeService;
import com.dtached.ranking.domain.entity.RankingSnapshot;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Admin endpoints for the rankings system (plan F-group). Compute is the
 * only mutation in this commit; F.6 (#767) layers manual override on top.
 *
 * <p>{@code @PreAuthorize} routes through {@link com.dtached.auth.application.security.StaffPermissionEvaluator}
 * — only ADMIN and STAFF callers can trigger a compute. League operators
 * who want to expose new rankings without writing SQL.
 */
@RestController
@RequestMapping("/api/admin/rankings")
@RequiredArgsConstructor
@PreAuthorize("@staffPermissionEvaluator.isStaffOrAdmin(authentication)")
public class AdminRankingController {

    private final RankingComputeService rankingComputeService;

    /** Compute a fresh team-rankings snapshot for the given scope. */
    @PostMapping("/teams/compute")
    public ResponseEntity<Map<String, Object>> computeTeamRankings(
            @Valid @RequestBody ComputeRankingRequest request) {
        RankingSnapshot snapshot = rankingComputeService.computeTeamRankings(request);
        return ResponseEntity.ok(Map.of(
                "snapshotId", snapshot.getId(),
                "computedAt", snapshot.getComputedAt(),
                "entryCount", snapshot.getEntries().size()
        ));
    }

    /** Compute a fresh player-rankings snapshot (plan F.3 / issue #755). */
    @PostMapping("/players/compute")
    public ResponseEntity<Map<String, Object>> computePlayerRankings(
            @Valid @RequestBody ComputeRankingRequest request) {
        RankingSnapshot snapshot = rankingComputeService.computePlayerRankings(request);
        return ResponseEntity.ok(Map.of(
                "snapshotId", snapshot.getId(),
                "computedAt", snapshot.getComputedAt(),
                "entryCount", snapshot.getEntries().size()
        ));
    }
}
