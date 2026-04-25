package com.dtached.player.application.service;

import com.dtached.player.domain.entity.Player;
import com.dtached.player.domain.entity.PlayerPrivacy;
import com.dtached.player.infrastructure.repository.PlayerPrivacyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.Period;
import java.time.format.DateTimeParseException;
import java.util.Optional;

/**
 * D.6 minor-safety default enforcement (issue #766).
 *
 * <p>Pure age computation + a best-effort persistence hook. When a player's
 * DOB indicates they are under 18, a {@link PlayerPrivacy} row is materialised
 * with {@code isMinor=true} and {@code hide_dob = hide_city =
 * hide_height_weight = hide_parent_contact = TRUE}. PublicDtoFilter (D.5)
 * already hides these fields whenever the row is missing OR a hide flag is
 * TRUE — this service makes the minor status explicit and audit-friendly.
 *
 * <p>The persistence hook is wrapped in try/catch and runs in a separate
 * transaction so a privacy-row write never rolls back the parent player
 * mutation (per CLAUDE.md "audit / observability inserts are best-effort").
 *
 * <p>Override / audit-log / parent-consent endpoints are deferred to a
 * follow-up issue.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MinorPrivacyService {

    /** Inclusive age cutoff: under 18 → minor. Exactly 18 → not a minor. */
    public static final int MINOR_AGE_CUTOFF = 18;

    private final PlayerPrivacyRepository privacyRepository;

    /**
     * Compute the player's age from their stored DOB string against today.
     * DOB is persisted as ISO {@code YYYY-MM-DD} via the wizard's
     * {@code <input type="date">}. Returns {@link Optional#empty()} when DOB
     * is null, blank, or unparseable (caller should treat as "unknown — do
     * not enforce"; PublicDtoFilter still applies its conservative default).
     */
    public Optional<Integer> calculateAge(String dob) {
        return calculateAge(dob, LocalDate.now());
    }

    /** Test seam — inject a fixed "today" for deterministic boundary tests. */
    Optional<Integer> calculateAge(String dob, LocalDate today) {
        if (dob == null || dob.isBlank()) {
            return Optional.empty();
        }
        try {
            LocalDate birth = LocalDate.parse(dob.trim());
            if (birth.isAfter(today)) {
                return Optional.empty();
            }
            return Optional.of(Period.between(birth, today).getYears());
        } catch (DateTimeParseException e) {
            return Optional.empty();
        }
    }

    /**
     * Returns true when the player's DOB indicates they are strictly under
     * {@link #MINOR_AGE_CUTOFF}. Unknown DOB → false (do not assume minor for
     * write-side decisions; the read-side filter already hides everything).
     */
    public boolean isMinor(Player player) {
        if (player == null) return false;
        return calculateAge(player.getDob())
                .map(age -> age < MINOR_AGE_CUTOFF)
                .orElse(false);
    }

    /**
     * Hook called from Player create + DOB-update paths. Best-effort:
     * exceptions are logged and swallowed so a privacy persistence failure
     * never rolls back the caller's player save. Runs in REQUIRES_NEW so a
     * downstream RuntimeException here does not poison the parent tx.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void enforceMinorDefaults(Player player) {
        if (player == null || player.getId() == null) {
            return;
        }
        try {
            boolean minor = isMinor(player);
            PlayerPrivacy privacy = privacyRepository.findByPlayerId(player.getId())
                    .orElse(null);

            if (privacy == null) {
                if (!minor) {
                    // 18+ with no row → leave it to PublicDtoFilter's
                    // conservative default. Adult opt-in row creation is out
                    // of scope for this issue.
                    return;
                }
                privacy = PlayerPrivacy.builder()
                        .player(player)
                        .isMinor(true)
                        .hideDob(true)
                        .hideCity(true)
                        .hideHeightWeight(true)
                        .hideParentContact(true)
                        .build();
                privacyRepository.save(privacy);
                return;
            }

            // Existing row: refresh is_minor and re-apply hide_* defaults
            // when the player is a minor. Do NOT downgrade hide_* flags when
            // they age into 18 — admins keep manual control via the future
            // override endpoint.
            boolean dirty = false;
            if (!Boolean.valueOf(minor).equals(privacy.getIsMinor())) {
                privacy.setIsMinor(minor);
                dirty = true;
            }
            if (minor) {
                if (!Boolean.TRUE.equals(privacy.getHideDob())) { privacy.setHideDob(true); dirty = true; }
                if (!Boolean.TRUE.equals(privacy.getHideCity())) { privacy.setHideCity(true); dirty = true; }
                if (!Boolean.TRUE.equals(privacy.getHideHeightWeight())) { privacy.setHideHeightWeight(true); dirty = true; }
                if (!Boolean.TRUE.equals(privacy.getHideParentContact())) { privacy.setHideParentContact(true); dirty = true; }
            }
            if (dirty) {
                privacyRepository.save(privacy);
            }
        } catch (RuntimeException ex) {
            log.warn("enforceMinorDefaults failed for playerId={} — skipping (best-effort)",
                    player.getId(), ex);
        }
    }
}
