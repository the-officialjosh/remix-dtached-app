package com.dtached.player.application.service;

import com.dtached.auth.application.service.UserService;
import com.dtached.auth.domain.entity.User;
import com.dtached.player.api.request.UpdateFootballProfileRequest;
import com.dtached.player.api.response.PlayerDTO;
import com.dtached.player.domain.entity.Player;
import com.dtached.player.infrastructure.mapper.PlayerMapper;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Handles profile-field mutations: coach-driven football profile edits
 * and self-service active-card-tier updates (issue #582).
 *
 * <p>Split out of {@link PlayerService} as part of W6 (issue #681). The
 * public contract mirrors the original facade methods so every existing
 * caller is unaffected; see {@link PlayerService} for the forwarding
 * surface retained for backwards compatibility.
 */
@Service
@RequiredArgsConstructor
public class PlayerProfileService {

    private final PlayerRepository playerRepository;
    private final PlayerMapper playerMapper;
    private final UserService userService;

    /**
     * Update player's football profile.
     * Permission-split logic: Coach or Team Manager on the same team can edit certain fields.
     */
    @Transactional
    public void updateFootballProfile(String staffEmail, Long playerId, UpdateFootballProfileRequest data) {
        User staff = userService.findByEmail(staffEmail);

        Player player = playerRepository.findById(playerId)
                .orElseThrow(() -> new RuntimeException("Player not found"));

        if (player.getTeam() == null) {
            throw new IllegalStateException("Player is not on a team");
        }

        // Ensure staff is on the SAME team
        boolean isStaffOnTeam = player.getTeam().getStaff().stream()
                .anyMatch(ts -> ts.getUser().getId().equals(staff.getId()));

        if (!isStaffOnTeam) {
            throw new IllegalStateException("You are not authorized to edit this player's profile");
        }

        // Apply changes
        if (data.getBio() != null) player.setBio(data.getBio());
        if (data.getPosition() != null) player.setTeamPosition(data.getPosition());
        if (data.getNumber() != null) {
            if (data.getNumber().isBlank()) {
                player.setNumber(null);
            } else {
                try {
                    player.setNumber(Integer.parseInt(data.getNumber()));
                } catch (NumberFormatException e) {
                    // ignore invalid number formatting
                }
            }
        }

        if (data.getHeight() != null) player.setHeight(data.getHeight());
        if (data.getWeight() != null) player.setWeight(data.getWeight());

        if (data.getJerseySize() != null) player.setJerseySize(data.getJerseySize());
        if (data.getShortsSize() != null) player.setShortsSize(data.getShortsSize());

        if (data.getSchoolClub() != null) player.setSchoolClub(data.getSchoolClub());
        if (data.getVideoUrl() != null) player.setVideoUrl(data.getVideoUrl());

        if (data.getOpenToOffers() != null) {
            player.setOpenToOffers(Boolean.parseBoolean(data.getOpenToOffers()));
        }

        playerRepository.save(player);
    }

    /**
     * Set the authenticated player's active card tier (issue #582).
     *
     * <p>Server-side unlock validation — never trust the client. Each tier
     * has its own gate; throws {@link IllegalStateException} if the player
     * has not satisfied that tier's unlock condition.
     */
    @Transactional
    public PlayerDTO updateActiveCardTier(String email, Integer tier) {
        if (tier == null || tier < 1 || tier > 4) {
            throw new IllegalArgumentException("Tier must be 1..4");
        }
        User user = userService.findByEmail(email);
        Player player = playerRepository.findFirstByUserId(user.getId())
                .orElseThrow(() -> new RuntimeException("No player profile found"));

        switch (tier) {
            case 2 -> {
                if (!player.isProfileComplete()) {
                    throw new IllegalStateException("Tier 2 requires a complete profile");
                }
            }
            case 3 -> {
                if (player.getTeam() == null) {
                    throw new IllegalStateException("Tier 3 requires team membership");
                }
            }
            case 4 -> {
                int max = player.getMaxUnlockedCardTier() == null ? 1 : player.getMaxUnlockedCardTier();
                if (max < 4) {
                    throw new IllegalStateException("Tier 4 requires a card purchase");
                }
            }
            default -> { /* tier 1 always allowed */ }
        }

        player.setActiveCardTier(tier);
        playerRepository.save(player);
        return playerMapper.toDTO(player);
    }
}
