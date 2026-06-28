package com.dtached.admin.application.service;


import com.dtached.audit.application.service.AuditService;
import com.dtached.admin.api.request.AdminPlayerUpsertRequest;
import com.dtached.admin.api.request.UpdatePlayerPhotoRequest;
import com.dtached.admin.api.request.UpdatePlayerStatsRequest;
import com.dtached.admin.api.request.UpdatePricingTierRequest;
import com.dtached.admin.api.request.UpdateScoutingProfileRequest;
import com.dtached.player.api.response.PlayerDTO;
import com.dtached.player.infrastructure.mapper.PlayerMapper;
import com.dtached.player.domain.entity.Player;
import com.dtached.payment.domain.entity.PricingTier;
import com.dtached.team.domain.entity.Team;
import com.dtached.player.application.service.ProfileReviewService;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.payment.infrastructure.repository.PricingTierRepository;
import com.dtached.team.infrastructure.repository.TeamRepository;
import com.dtached.shared.util.TagGenerator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class AdminPlayerService {

    private final PlayerRepository playerRepository;
    private final TeamRepository teamRepository;
    private final PricingTierRepository pricingTierRepository;
    private final PlayerMapper playerMapper;
    private final AuditService auditService;
    private final ProfileReviewService profileReviewService;

    @Transactional
    public PlayerDTO createPlayer(AdminPlayerUpsertRequest data) {
        Team team = resolveTeam(data.getTeamId());
        Player player = Player.builder()
                .firstName(requireText(data.getFirstName(), "First name"))
                .lastName(requireText(data.getLastName(), "Last name"))
                .position(blankToNull(data.getPosition()))
                .number(data.getJerseyNumber())
                .team(team)
                .dob(blankToNull(data.getDob()))
                .gender(blankToNull(data.getGender()))
                .photoUrl(blankToNull(data.getPhotoUrl()))
                .cardPhotoUrl(blankToNull(data.getCardPhotoUrl()))
                .status(team != null ? "ON_TEAM" : "FREE_AGENT")
                .playerTag(TagGenerator.generate())
                .isVerified(false)
                .jerseyConfirmed(false)
                .openToOffers(false)
                .build();

        Player saved = playerRepository.save(player);
        auditService.logAction("PLAYERS", saved.getId(), "CREATE", null, null,
                "Admin created player: " + saved.getFirstName() + " " + saved.getLastName());
        return playerMapper.toDTO(saved);
    }

    @Transactional
    public PlayerDTO updatePlayer(Long playerId, AdminPlayerUpsertRequest data) {
        Player player = playerRepository.findById(playerId)
                .orElseThrow(() -> new RuntimeException("Player not found"));

        if (data.getFirstName() != null && !data.getFirstName().isBlank()) player.setFirstName(data.getFirstName().trim());
        if (data.getLastName() != null && !data.getLastName().isBlank()) player.setLastName(data.getLastName().trim());
        if (data.getPosition() != null) player.setPosition(blankToNull(data.getPosition()));
        if (data.getJerseyNumber() != null) player.setNumber(data.getJerseyNumber());
        if (data.getDob() != null) player.setDob(blankToNull(data.getDob()));
        if (data.getGender() != null) player.setGender(blankToNull(data.getGender()));
        if (data.getPhotoUrl() != null) player.setPhotoUrl(blankToNull(data.getPhotoUrl()));
        if (data.getCardPhotoUrl() != null) player.setCardPhotoUrl(blankToNull(data.getCardPhotoUrl()));
        if (data.getTeamId() != null || player.getTeam() != null) {
            Team team = resolveTeam(data.getTeamId());
            player.setTeam(team);
            player.setStatus(team != null ? "ON_TEAM" : "FREE_AGENT");
        }

        playerRepository.save(player);
        auditService.logAction("PLAYERS", playerId, "UPDATE", null, null,
                "Admin updated player: " + player.getFirstName() + " " + player.getLastName());
        return playerMapper.toDTO(player);
    }

    /**
     * Set a player's headshot / card photo from the admin dashboard (#975).
     *
     * <p>Dedicated path so a photo upload never disturbs name/team. Both URLs
     * are optional; {@code null} leaves the stored value unchanged.
     */
    @Transactional
    public PlayerDTO updatePhoto(Long playerId, UpdatePlayerPhotoRequest data) {
        Player player = playerRepository.findById(playerId)
                .orElseThrow(() -> new RuntimeException("Player not found"));

        if (data.getPhotoUrl() != null) player.setPhotoUrl(blankToNull(data.getPhotoUrl()));
        if (data.getCardPhotoUrl() != null) player.setCardPhotoUrl(blankToNull(data.getCardPhotoUrl()));

        Player saved = playerRepository.save(player);
        auditService.logAction("PLAYERS", saved.getId(), "PHOTO_UPDATE", null, null,
                "Admin updated photo for " + saved.getFirstName() + " " + saved.getLastName());
        return playerMapper.toDTO(saved);
    }

    /**
     * Persist a player's admin-entered season stat totals (#976).
     *
     * <p>Each total is optional: a {@code null} leaves the stored value
     * unchanged, so the editor can patch a single stat without resending the
     * rest. These flat totals are independent of the per-game
     * {@code PlayerGameStat} system that powers the event leaderboards.
     */
    @Transactional
    public PlayerDTO updateStats(UpdatePlayerStatsRequest data) {
        Player player = playerRepository.findById(data.getPlayerId())
                .orElseThrow(() -> new RuntimeException("Player not found"));

        UpdatePlayerStatsRequest.Stats s = data.getStats();
        if (s != null) {
            if (s.getTotalYards() != null) player.setTotalYards(s.getTotalYards());
            if (s.getTotalCatches() != null) player.setTotalCatches(s.getTotalCatches());
            if (s.getTotalTouchdowns() != null) player.setTotalTouchdowns(s.getTotalTouchdowns());
            if (s.getTotalInterceptions() != null) player.setTotalInterceptions(s.getTotalInterceptions());
            if (s.getTotalPassYards() != null) player.setTotalPassYards(s.getTotalPassYards());
            if (s.getTotalPassAttempts() != null) player.setTotalPassAttempts(s.getTotalPassAttempts());
            if (s.getTotalPassCompletions() != null) player.setTotalPassCompletions(s.getTotalPassCompletions());
            if (s.getTotalSacks() != null) player.setTotalSacks(s.getTotalSacks());
        }

        Player saved = playerRepository.save(player);
        auditService.logAction("PLAYERS", saved.getId(), "STATS_UPDATE", null, null,
                "Admin updated season stats for " + saved.getFirstName() + " " + saved.getLastName());
        return playerMapper.toDTO(saved);
    }

    @Transactional
    public void deletePlayer(Long playerId) {
        Player player = playerRepository.findById(playerId)
                .orElseThrow(() -> new RuntimeException("Player not found"));
        String name = player.getFirstName() + " " + player.getLastName();
        playerRepository.delete(player);
        auditService.logAction("PLAYERS", playerId, "DELETE", null, null,
                "Admin deleted player: " + name);
        log.info("🗑️ PLAYER DELETED: {} (id={})", name, playerId);
    }

    /**
     * List players with optional status and position filters.
     */
    @Transactional(readOnly = true)
    public List<Player> getPlayers(String status, String position) {
        if (status != null && position != null) {
            return playerRepository.findByStatusAndPosition(status, position);
        } else if (status != null) {
            return playerRepository.findByStatus(status);
        } else {
            return playerRepository.findAll();
        }
    }

    /**
     * Mark a player as grace-verified.
     */
    @Transactional
    public void graceVerifyPlayer(Long playerId) {
        Player player = playerRepository.findById(playerId)
                .orElseThrow(() -> new RuntimeException("Player not found"));
        player.setIsVerified(true);
        playerRepository.save(player);
    }

    /**
     * Override a player's waiver status.
     */
    @Transactional
    public void overrideWaiverStatus(Long playerId, String newStatus, String adminEmail) {
        Player player = playerRepository.findById(playerId)
                .orElseThrow(() -> new RuntimeException("Player not found"));
        player.setWaiverStatus(newStatus);
        if ("SIGNED".equals(newStatus)) {
            player.setWaiverSignedAt(java.time.LocalDateTime.now());
        }
        playerRepository.save(player);
        auditService.logAction("PLAYERS", playerId, "WAIVER_OVERRIDE", null, null,
                "Admin " + adminEmail + " set waiver status to " + newStatus);
    }

    /**
     * Force-verify a player's identity.
     */
    @Transactional
    public void forceVerifyPlayer(Long playerId, String adminEmail) {
        Player player = playerRepository.findById(playerId)
                .orElseThrow(() -> new RuntimeException("Player not found"));
        player.setIsVerified(true);
        playerRepository.save(player);
        auditService.logAction("PLAYERS", playerId, "FORCE_VERIFY", null, null,
                "Admin " + adminEmail + " force-verified player "
                        + player.getFirstName() + " " + player.getLastName());
    }

    /**
     * Update pricing tier fields.
     *
     * <p>{@code paymentTiers} is a single-entry list cache (keyed with SimpleKey.EMPTY
     * by {@code PaymentQueryService.getPricingTiers}) — there is no per-ID SpEL key to
     * scope against, so {@code allEntries=true} is the only option.
     */
    @CacheEvict(value = "paymentTiers", allEntries = true)
    @Transactional
    public PricingTier updatePricingTier(Long tierId, UpdatePricingTierRequest data) {
        PricingTier tier = pricingTierRepository.findById(tierId)
                .orElseThrow(() -> new RuntimeException("Pricing tier not found"));
        if (data.getPriceCents() != null) {
            tier.setPriceCents(data.getPriceCents());
        }
        if (data.getDescription() != null) {
            tier.setDescription(data.getDescription());
        }
        if (data.getIsActive() != null) {
            tier.setIsActive(data.getIsActive());
        }
        return pricingTierRepository.save(tier);
    }

    /**
     * Curate the recruiter-facing scouting profile for a player (issue #773 / F.7).
     *
     * <p>Every field on the request is optional. {@code null} means
     * "leave unchanged"; an empty/blank string means "clear the field".
     * Numeric height/weight are persisted to the existing {@code height} /
     * {@code weight} String columns as plain integer strings — there is no
     * height_cm/weight_kg column, and adding one would conflict with the
     * onboarding wizard that already writes these as strings.
     */
    @Transactional
    public PlayerDTO updateScoutingProfile(Long playerId,
                                           UpdateScoutingProfileRequest data,
                                           String adminEmail) {
        Player player = playerRepository.findById(playerId)
                .orElseThrow(() -> new RuntimeException("Player not found"));

        if (data.getBio() != null) player.setBio(blankToNull(data.getBio()));
        if (data.getPosition() != null) player.setPosition(blankToNull(data.getPosition()));
        if (data.getHeightCm() != null) player.setHeight(String.valueOf(data.getHeightCm()));
        if (data.getWeightKg() != null) player.setWeight(String.valueOf(data.getWeightKg()));
        if (data.getGraduationYear() != null) player.setGraduationYear(data.getGraduationYear());
        if (data.getTeamHistory() != null) player.setTeamHistory(blankToNull(data.getTeamHistory()));
        if (data.getAwards() != null) player.setAwards(blankToNull(data.getAwards()));
        if (data.getScoutingSlug() != null) player.setScoutingSlug(blankToNull(data.getScoutingSlug()));

        Player saved = playerRepository.save(player);
        auditService.logAction("PLAYERS", playerId, "SCOUTING_PROFILE_UPDATE", null, null,
                "Admin " + adminEmail + " updated scouting profile for "
                        + saved.getFirstName() + " " + saved.getLastName());

        // F.10 (#790) — any scouting-profile mutation pulls the profile back
        // from the public surface and queues it for admin re-review.
        profileReviewService.submitForReview(saved.getId());

        return playerMapper.toDTO(saved);
    }

    private Team resolveTeam(Long teamId) {
        if (teamId == null) return null;
        return teamRepository.findById(teamId)
                .orElseThrow(() -> new RuntimeException("Team not found"));
    }

    private String requireText(String value, String label) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(label + " is required");
        }
        return value.trim();
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
