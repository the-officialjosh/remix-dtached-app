package com.dtached.player.application.service;

import com.dtached.auth.application.service.UserService;
import com.dtached.auth.domain.entity.User;
import com.dtached.player.domain.entity.Player;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Handles player identity verification flows.
 *
 * <p>Split out of {@link PlayerService} as part of W6 (issue #681). The
 * public contract mirrors the original facade methods so every existing
 * caller is unaffected; see {@link PlayerService} for the forwarding
 * surface retained for backwards compatibility.
 */
@Service
@RequiredArgsConstructor
public class PlayerVerificationService {

    private final PlayerRepository playerRepository;
    private final UserService userService;

    /**
     * Verify a player's identity. Admin can verify any player by ID.
     * A player can verify themselves (playerId = null → uses own profile).
     */
    @Transactional
    public void verifyPlayer(String email, Long playerId) {
        User user = userService.findByEmail(email);

        Player player;
        if (playerId != null) {
            // Admin verifying a specific player
            player = playerRepository.findById(playerId)
                    .orElseThrow(() -> new RuntimeException("Player not found"));
        } else {
            // Self-verification
            player = playerRepository.findFirstByUserId(user.getId())
                    .orElseThrow(() -> new RuntimeException("No player profile found"));
        }

        player.setIsVerified(true);
        playerRepository.save(player);
    }

    /**
     * Verify a player by id — idempotently sets isVerified=true.
     * Differs from {@link #verifyPlayer(String, Long)} which also performs
     * a user-email lookup; this variant is the staff endpoint's direct path.
     */
    @Transactional
    public void verifyPlayerById(Long playerId) {
        Player player = playerRepository.findById(playerId)
                .orElseThrow(() -> new RuntimeException("Player not found"));
        player.setIsVerified(true);
        playerRepository.save(player);
    }
}
