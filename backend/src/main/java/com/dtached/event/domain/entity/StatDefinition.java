package com.dtached.event.domain.entity;

import com.dtached.event.domain.enums.StatAggregateType;
import com.dtached.event.domain.enums.StatSide;
import com.dtached.event.domain.enums.StatSportFormat;
import com.dtached.shared.domain.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * Immutable seed data for game statistics. Each definition specifies:
 * - code (unique, format-prefixed: 7v7_, 5v5girls_)
 * - label (human-readable)
 * - sport format (SEVEN_V_SEVEN, FIVE_V_FIVE_GIRLS_FLAG)
 * - side (OFFENSIVE, DEFENSIVE, SPECIAL)
 * - aggregate strategy (SUM, MAX, COUNT) — used by standings recomputation
 *
 * StatDefinition rows are never soft-deleted; they are immutable seed data.
 *
 * <p>References issue #741 — Tournament v2 E.1.
 */
@Entity
@Table(name = "stat_definition")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@EqualsAndHashCode(of = "id", callSuper = false)
public class StatDefinition extends BaseEntity {

    @Column(name = "code", nullable = false, length = 64, unique = true)
    private String code;

    @Column(name = "label", nullable = false, length = 128)
    private String label;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "sport_format", nullable = false, length = 32)
    private StatSportFormat sportFormat;

    @Enumerated(EnumType.STRING)
    @Column(name = "side", nullable = false, length = 16)
    private StatSide side;

    @Enumerated(EnumType.STRING)
    @Column(name = "aggregate_type", nullable = false, length = 8)
    private StatAggregateType aggregateType;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
