package com.dtached.admin.api.response;

import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * Media upload/publish counts widget for the admin operations overview (K.9, issue #858).
 *
 * <p>Terminology mapping from the original spec to the actual domain model:
 * <ul>
 *   <li>"total / totalAssets" → COUNT of all {@code media} rows</li>
 *   <li>"uploaded" → {@code uploadedCount} == {@code totalAssets}. The domain has no
 *       pre-upload state: a {@code Media} row is created only after the upload completes,
 *       so every row in the table is already "uploaded".</li>
 *   <li>"published" → {@code publishedCount}: rows with
 *       {@code visibility = MediaVisibility.PUBLIC}</li>
 *   <li>"draft" → {@code draftCount}: rows with
 *       {@code visibility = MediaVisibility.DRAFT}</li>
 *   <li>"unlisted" → {@code unlistedCount}: rows with
 *       {@code visibility = MediaVisibility.UNLISTED}</li>
 *   <li>"processing" — <strong>omitted</strong>. There is no processing state in the
 *       domain model. {@code Media} extends {@code BaseEntity} (not
 *       {@code SoftDeletableEntity}), so all rows are live and represent fully persisted
 *       assets.</li>
 * </ul>
 *
 * <p>Top-level counts are the sums of all {@link EventBucket} rows.
 * The {@code byEvent} list follows the same sort order as the repository query:
 * named-event buckets first (ordered by eventId), null-event bucket last.
 */
@Data
@Builder
public class MediaActivityDTO {

    /**
     * Total media assets across all events and scopes.
     */
    private long totalAssets;

    /**
     * Count of uploaded media assets. Equal to {@code totalAssets} by definition:
     * the domain model has no "pre-upload" state — records exist only after upload
     * completes. This field is retained for spec compatibility.
     */
    private long uploadedCount;

    /**
     * Count of media with {@code visibility = DRAFT} (not yet visible to the public).
     */
    private long draftCount;

    /**
     * Count of media with {@code visibility = PUBLIC} (visible to all users).
     */
    private long publishedCount;

    /**
     * Count of media with {@code visibility = UNLISTED}
     * (accessible by direct link but not listed in public galleries).
     */
    private long unlistedCount;

    /**
     * Per-event breakdown; same bucketing rules as the top-level counters.
     * Media not linked to any event surfaces as a single null-event bucket, sorted last.
     */
    private List<EventBucket> byEvent;

    /**
     * Per-event media visibility summary row.
     *
     * <p>{@code eventId} and {@code eventName} are {@code null} for media not linked
     * to any event (e.g. player-scoped or team-scoped media). The null-event bucket
     * is always last in the {@code byEvent} list.
     */
    @Data
    @Builder
    public static class EventBucket {

        /** Event id; may be null for media not attached to an event. */
        private Long eventId;

        /** Event name; null when {@code eventId} is null. */
        private String eventName;

        /** Total media count for this bucket. */
        private long totalAssets;

        /** PUBLIC media count for this bucket. */
        private long publishedCount;

        /** DRAFT media count for this bucket. */
        private long draftCount;

        /** UNLISTED media count for this bucket. */
        private long unlistedCount;
    }
}
