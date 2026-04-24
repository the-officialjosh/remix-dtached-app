package com.dtached.ranking.api.controller;

import com.dtached.auth.application.service.UserService;
import com.dtached.ranking.api.request.ComputeRankingRequest;
import com.dtached.ranking.api.request.RankingOverrideRequest;
import com.dtached.ranking.api.response.RankingOverrideDTO;
import com.dtached.ranking.application.service.RankingComputeService;
import com.dtached.ranking.application.service.RankingOverrideService;
import com.dtached.ranking.domain.entity.RankingSnapshot;
import com.dtached.ranking.domain.enums.RankingScopeType;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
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
    private final RankingOverrideService rankingOverrideService;
    private final UserService userService;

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

    /** Issue or replace a manual rank override (plan F.6 / issue #767). */
    @PostMapping("/overrides")
    public ResponseEntity<RankingOverrideDTO> createOverride(
            @Valid @RequestBody RankingOverrideRequest request,
            Authentication authentication) {
        Long performedBy = userService.findByEmail(authentication.getName()).getId();
        return ResponseEntity.ok(rankingOverrideService.createOrReplace(request, performedBy));
    }

    /** List active overrides in scope so admin UI can show + un-do them. */
    @GetMapping("/overrides")
    public ResponseEntity<List<RankingOverrideDTO>> listOverrides(
            @RequestParam(name = "scopeType", defaultValue = "EVENT") RankingScopeType scopeType,
            @RequestParam("scopeRef") String scopeRef,
            @RequestParam(name = "season", required = false) Integer season) {
        return ResponseEntity.ok(
                rankingOverrideService.listInScope(scopeType, scopeRef, season));
    }

    /** Revoke a previously issued override. Soft-delete keeps the audit row. */
    @DeleteMapping("/overrides/{id}")
    public ResponseEntity<Void> deleteOverride(
            @PathVariable Long id, Authentication authentication) {
        Long performedBy = userService.findByEmail(authentication.getName()).getId();
        boolean removed = rankingOverrideService.softDelete(id, performedBy);
        return removed ? ResponseEntity.noContent().build()
                       : ResponseEntity.notFound().build();
    }
}
