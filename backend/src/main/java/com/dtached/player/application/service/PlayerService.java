package com.dtached.player.application.service;

import com.dtached.shared.domain.enums.Division;
import com.dtached.player.api.request.UpdateFootballProfileRequest;
import com.dtached.player.api.response.PlayerDTO;
import com.dtached.player.api.response.PlayerSummaryDTO;
import com.dtached.player.domain.entity.Player;
import com.dtached.registration.api.request.PlayerRegistrationRequest;
import com.dtached.team.api.response.TeamDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Thin facade over the four focused player services split out in W6
 * (issue #681):
 *
 * <ul>
 *   <li>{@link PlayerCrudService} — registration, self-lookups, tag lookup,
 *       list/count reads.</li>
 *   <li>{@link PlayerVerificationService} — identity verification (admin/self).</li>
 *   <li>{@link PlayerFreeAgentService} — market discovery, visibility toggles,
 *       coach-driven releases.</li>
 *   <li>{@link PlayerProfileService} — football profile + active-card-tier
 *       mutations.</li>
 * </ul>
 *
 * <p>The facade is retained so existing callers (PlayerController,
 * CoachController, DocuSignService, TransferService, StaffService,
 * AdminDashboardService) need no changes. New code should depend on the
 * specific sub-service for the behaviour it needs.
 */
@Service
@RequiredArgsConstructor
public class PlayerService {

    private final PlayerCrudService playerCrudService;
    private final PlayerVerificationService playerVerificationService;
    private final PlayerFreeAgentService playerFreeAgentService;
    private final PlayerProfileService playerProfileService;

    // ───────────────────────── CRUD + lookups ─────────────────────────

    /** @see PlayerCrudService#registerPlayer(String, PlayerRegistrationRequest) */
    public PlayerDTO registerPlayer(String email, PlayerRegistrationRequest request) {
        return playerCrudService.registerPlayer(email, request);
    }

    /** @see PlayerCrudService#getMyPlayer(String) */
    public PlayerDTO getMyPlayer(String email) {
        return playerCrudService.getMyPlayer(email);
    }

    /** @see PlayerCrudService#getMyTeam(String) */
    public TeamDTO getMyTeam(String email) {
        return playerCrudService.getMyTeam(email);
    }

    /** @see PlayerCrudService#getPlayerByTag(String) */
    public PlayerDTO getPlayerByTag(String tag) {
        return playerCrudService.getPlayerByTag(tag);
    }

    /** @see PlayerCrudService#findByUserEmail(String) */
    public Player findByUserEmail(String email) {
        return playerCrudService.findByUserEmail(email);
    }

    /** @see PlayerCrudService#countAll() */
    public long countAll() {
        return playerCrudService.countAll();
    }

    /** @see PlayerCrudService#countOnboarded() */
    public long countOnboarded() {
        return playerCrudService.countOnboarded();
    }

    /** @see PlayerCrudService#countUnverified() */
    public long countUnverified() {
        return playerCrudService.countUnverified();
    }

    /** @see PlayerCrudService#countByStatus(String) */
    public long countByStatus(String status) {
        return playerCrudService.countByStatus(status);
    }

    /** @see PlayerCrudService#findAll() */
    public List<Player> findAll() {
        return playerCrudService.findAll();
    }

    /** @see PlayerCrudService#findById(Long) */
    public Player findById(Long playerId) {
        return playerCrudService.findById(playerId);
    }

    // ───────────────────────── Verification ─────────────────────────

    /** @see PlayerVerificationService#verifyPlayer(String, Long) */
    public void verifyPlayer(String email, Long playerId) {
        playerVerificationService.verifyPlayer(email, playerId);
    }

    /** @see PlayerVerificationService#verifyPlayerById(Long) */
    public void verifyPlayerById(Long playerId) {
        playerVerificationService.verifyPlayerById(playerId);
    }

    // ───────────────────────── Free agent market ─────────────────────────

    /** @see PlayerFreeAgentService#getFreeAgents(String, boolean) */
    public List<PlayerSummaryDTO> getFreeAgents(String position, boolean includeUnverified) {
        return playerFreeAgentService.getFreeAgents(position, includeUnverified);
    }

    public List<PlayerSummaryDTO> getRecruitableFreeAgents(String position, boolean includeUnverified, Division division) {
        return playerFreeAgentService.getRecruitableFreeAgents(position, includeUnverified, division);
    }

    /** @see PlayerFreeAgentService#toggleFreeAgentVisibility(String) */
    public boolean toggleFreeAgentVisibility(String email) {
        return playerFreeAgentService.toggleFreeAgentVisibility(email);
    }

    /** @see PlayerFreeAgentService#setFreeAgentVisibility(String, boolean) */
    public boolean setFreeAgentVisibility(String email, boolean visible) {
        return playerFreeAgentService.setFreeAgentVisibility(email, visible);
    }

    /** @see PlayerFreeAgentService#releasePlayer(String, Long) */
    public void releasePlayer(String staffEmail, Long playerId) {
        playerFreeAgentService.releasePlayer(staffEmail, playerId);
    }

    // ───────────────────────── Profile mutations ─────────────────────────

    /** @see PlayerProfileService#updateFootballProfile(String, Long, UpdateFootballProfileRequest) */
    public void updateFootballProfile(String staffEmail, Long playerId, UpdateFootballProfileRequest data) {
        playerProfileService.updateFootballProfile(staffEmail, playerId, data);
    }

    /** @see PlayerProfileService#updateActiveCardTier(String, Integer) */
    public PlayerDTO updateActiveCardTier(String email, Integer tier) {
        return playerProfileService.updateActiveCardTier(email, tier);
    }
}
