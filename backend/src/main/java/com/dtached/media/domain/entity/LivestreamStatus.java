package com.dtached.media.domain.entity;

/**
 * Lifecycle state for a {@link Livestream} (issue #806).
 *
 * <p>Legal transitions:
 * <ul>
 *   <li>{@code SCHEDULED → LIVE} (stream goes on air)</li>
 *   <li>{@code LIVE → ENDED} (broadcast finished)</li>
 *   <li>{@code SCHEDULED → ENDED} (cancelled before airing)</li>
 * </ul>
 * Anything else is rejected by {@code LivestreamService.transitionStatus}.
 */
public enum LivestreamStatus {
    SCHEDULED,
    LIVE,
    ENDED
}
