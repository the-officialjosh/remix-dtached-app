package com.dtached.media.domain.entity;

/**
 * Publication state for a Media record.
 *
 * <ul>
 *   <li>DRAFT   — not visible to public; default on upload.</li>
 *   <li>PUBLIC  — visible to all users.</li>
 *   <li>UNLISTED — accessible by direct link but not listed in public galleries.</li>
 * </ul>
 */
public enum MediaVisibility {
    DRAFT,
    PUBLIC,
    UNLISTED
}
