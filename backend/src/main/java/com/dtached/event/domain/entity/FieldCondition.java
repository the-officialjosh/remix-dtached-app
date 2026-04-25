package com.dtached.event.domain.entity;

/**
 * Surface/playability rating attached to a {@link Field}. Persisted as a
 * VARCHAR(20) with a CHECK constraint at the database level
 * (see V123 migration). Null is a valid value — it means "unknown / not
 * yet inspected".
 */
public enum FieldCondition {
    EXCELLENT,
    GOOD,
    FAIR,
    POOR
}
