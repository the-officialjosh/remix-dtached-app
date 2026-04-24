package com.dtached.media.domain.entity;

/**
 * Taggable entity types for {@link MediaTag}. Mirrors the DB CHECK constraint
 * on {@code media_tags.entity_type} — keep in sync with V93 migration.
 */
public enum MediaTagEntityType {
    EVENT,
    TEAM,
    PLAYER,
    GAME,
    DIVISION
}
