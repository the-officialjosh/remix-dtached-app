package com.dtached.shared.api.dto.publicapi;

import com.dtached.player.domain.entity.Player;
import com.dtached.player.domain.entity.PlayerPrivacy;

/**
 * Central rules for what {@code /api/public/**} endpoints are allowed to emit.
 * Authored in Wave 1 of the tournament v2 expansion (plan D.5, issue #761) as
 * a scaffold — every Wave-2 public-page DTO constructor calls through this
 * class so the leak-test suite (Group 10 / Wave-4 regression tests) has a
 * single enforcement point.
 *
 * <p>Defaults are conservative: if there is no PlayerPrivacy row yet, we treat
 * the player as a minor and hide everything that could identify a child.
 *
 * <p>This is a static-method class, not a Spring bean — filtering is pure and
 * has no IO. Unit-testable in isolation.
 */
public final class PublicDtoFilter {

    private PublicDtoFilter() {
        throw new AssertionError("no instances");
    }

    /** Return DOB only when the privacy record explicitly permits it. */
    public static String maskedDob(Player player, PlayerPrivacy privacy) {
        if (privacy == null || Boolean.TRUE.equals(privacy.getHideDob())) {
            return null;
        }
        return player.getDob();
    }

    /** Return city only when the privacy record explicitly permits it. */
    public static String maskedCity(Player player, PlayerPrivacy privacy) {
        if (privacy == null || Boolean.TRUE.equals(privacy.getHideCity())) {
            return null;
        }
        return player.getCity();
    }

    /** Return height only when the privacy record explicitly permits it. */
    public static String maskedHeight(Player player, PlayerPrivacy privacy) {
        if (privacy == null || Boolean.TRUE.equals(privacy.getHideHeightWeight())) {
            return null;
        }
        return player.getHeight();
    }

    /** Return weight only when the privacy record explicitly permits it. */
    public static String maskedWeight(Player player, PlayerPrivacy privacy) {
        if (privacy == null || Boolean.TRUE.equals(privacy.getHideHeightWeight())) {
            return null;
        }
        return player.getWeight();
    }

    /**
     * Fields that the public surface NEVER exposes regardless of privacy
     * settings — used by the leak-test suite. Any PII reachable from a
     * {@code /api/public/**} response that is on this list fails the test.
     */
    public static final String[] NEVER_PUBLIC_FIELDS = new String[] {
            "email",
            "phone",
            "emergency_contact",
            "emergency_phone",
            "parent_email",
            "parent_phone",
            "address",
            "waiver_envelope_id",
            "stripe_customer_id",
            "password_hash",
            "totp_secret"
    };
}
