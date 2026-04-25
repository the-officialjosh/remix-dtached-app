package com.dtached.player.application.service;

import com.dtached.audit.application.service.AuditService;
import com.dtached.auth.application.service.UserService;
import com.dtached.auth.domain.entity.User;
import com.dtached.player.domain.entity.Player;
import com.dtached.player.domain.entity.ProfileReview;
import com.dtached.player.domain.enums.ProfileReviewStatus;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.player.infrastructure.repository.ProfileReviewRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * State machine for the scouting profile review queue (issue #790, F.10).
 *
 * <p>Transitions:
 * <ul>
 *   <li>{@link #submitForReview} — creates a new PENDING row, unsets
 *       {@code players.is_public}. Called by the profile-edit hot path.</li>
 *   <li>{@link #approve} — terminal APPROVED, sets {@code is_public=true}.</li>
 *   <li>{@link #reject} — terminal REJECTED, keeps {@code is_public=false}.</li>
 *   <li>{@link #requestChanges} — terminal CHANGES_REQUESTED, unpublishes
 *       (in case it was previously approved).</li>
 * </ul>
 *
 * <p>Audit-log writes are delegated to {@link AuditService}, which already
 * swallows {@link org.springframework.dao.DataAccessException} so failures
 * never roll back the caller's transaction.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ProfileReviewService {

    private final ProfileReviewRepository reviewRepository;
    private final PlayerRepository playerRepository;
    private final UserService userService;
    private final AuditService auditService;

    /**
     * Queue a profile for review. Idempotent: if there's already a PENDING
     * row for this player no second row is inserted, but {@code is_public}
     * is still flipped to FALSE so a previously-approved profile is held
     * back until the new edit is reviewed.
     */
    @Transactional
    public ProfileReview submitForReview(Long playerId) {
        Player player = playerRepository.findById(playerId)
                .orElseThrow(() -> new EntityNotFoundException("Player not found: " + playerId));

        // Always pull the profile back from the public surface — the new edit
        // is unreviewed.
        player.setIsPublic(false);
        playerRepository.save(player);

        Optional<ProfileReview> existing = reviewRepository
                .findFirstByPlayerIdOrderBySubmittedAtDesc(playerId);
        if (existing.isPresent() && existing.get().getStatus() == ProfileReviewStatus.PENDING) {
            return existing.get();
        }

        ProfileReview review = ProfileReview.builder()
                .player(player)
                .status(ProfileReviewStatus.PENDING)
                .submittedAt(LocalDateTime.now())
                .build();
        ProfileReview saved = reviewRepository.save(review);

        auditService.logAction("PROFILE_REVIEW", saved.getId(), "SUBMIT", null, null,
                "Profile " + playerId + " submitted for review");
        return saved;
    }

    @Transactional
    public ProfileReview approve(Long playerId, String adminEmail) {
        ProfileReview review = requireLatest(playerId);
        User admin = userService.findByEmail(adminEmail);
        review.setStatus(ProfileReviewStatus.APPROVED);
        review.setReviewedBy(admin);
        review.setReviewedAt(LocalDateTime.now());
        review.setReason(null);

        Player player = review.getPlayer();
        player.setIsPublic(true);
        playerRepository.save(player);
        ProfileReview saved = reviewRepository.save(review);

        auditService.logAction("PROFILE_REVIEW", saved.getId(), "APPROVE",
                admin.getId(), null,
                "Admin " + adminEmail + " approved profile " + playerId);
        return saved;
    }

    @Transactional
    public ProfileReview reject(Long playerId, String adminEmail, String reason) {
        return decide(playerId, adminEmail, reason, ProfileReviewStatus.REJECTED, "REJECT");
    }

    @Transactional
    public ProfileReview requestChanges(Long playerId, String adminEmail, String reason) {
        return decide(playerId, adminEmail, reason,
                ProfileReviewStatus.CHANGES_REQUESTED, "REQUEST_CHANGES");
    }

    @Transactional(readOnly = true)
    public Page<ProfileReview> listByStatus(ProfileReviewStatus status, Pageable pageable) {
        if (status == null) {
            return reviewRepository.findAllBy(pageable);
        }
        return reviewRepository.findByStatus(status, pageable);
    }

    @Transactional(readOnly = true)
    public ProfileReview getReviewStatus(Long playerId) {
        return reviewRepository.findFirstByPlayerIdOrderBySubmittedAtDesc(playerId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "No review record for player " + playerId));
    }

    @Transactional(readOnly = true)
    public Optional<ProfileReview> findLatest(Long playerId) {
        return reviewRepository.findFirstByPlayerIdOrderBySubmittedAtDesc(playerId);
    }

    // ── internal helpers ──────────────────────────────────────────────

    private ProfileReview decide(Long playerId, String adminEmail, String reason,
                                 ProfileReviewStatus status, String auditAction) {
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("Reason is required");
        }
        ProfileReview review = requireLatest(playerId);
        User admin = userService.findByEmail(adminEmail);
        review.setStatus(status);
        review.setReviewedBy(admin);
        review.setReviewedAt(LocalDateTime.now());
        review.setReason(reason);

        Player player = review.getPlayer();
        player.setIsPublic(false);
        playerRepository.save(player);
        ProfileReview saved = reviewRepository.save(review);

        auditService.logAction("PROFILE_REVIEW", saved.getId(), auditAction,
                admin.getId(), null,
                "Admin " + adminEmail + " " + auditAction.toLowerCase()
                        + " profile " + playerId);
        return saved;
    }

    private ProfileReview requireLatest(Long playerId) {
        return reviewRepository.findFirstByPlayerIdOrderBySubmittedAtDesc(playerId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "No pending review for player " + playerId));
    }
}
