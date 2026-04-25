package com.dtached.checkin.domain.entity;

/**
 * Lifecycle state for a {@link QrSigningSecret} (issue #795 H.2).
 *
 * <ul>
 *   <li>{@code ACTIVE} — currently signs new tokens. At most one row may hold
 *       this status (enforced by a partial unique index in V97).</li>
 *   <li>{@code DEPRECATED} — no longer signs, but still verifies in-flight
 *       tokens during the rotation grace period.</li>
 *   <li>{@code REVOKED} — terminally invalid; any token referencing it is
 *       rejected immediately regardless of signature.</li>
 * </ul>
 */
public enum QrSigningSecretStatus {
    ACTIVE,
    DEPRECATED,
    REVOKED
}
