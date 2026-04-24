package com.dtached.media.domain.entity;

/**
 * Supported livestream providers. Mirrors the CHECK constraint on
 * {@code livestreams.provider} — keep in sync with V95 migration.
 */
public enum LivestreamProvider {
    YOUTUBE,
    TWITCH,
    VIMEO,
    CUSTOM
}
