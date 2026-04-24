package com.dtached.event.domain.entity;

import com.dtached.event.domain.enums.TiebreakerType;
import com.dtached.shared.domain.entity.SoftDeletableEntity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Per-event tiebreaker ladder. The {@code tiebreakerOrder} column stores a
 * comma-separated list of {@link TiebreakerType} enum names in application
 * order — the first entry is applied first to break ties, and so on.
 *
 * <p>Stored as CSV rather than JSON so H2-backed slice tests don't require
 * the Hibernate JSON type to be registered.
 *
 * <p>Issue #740 — Tournament v2 B.3.
 */
@Entity
@Table(name = "event_tiebreaker_config")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public class EventTiebreakerConfig extends SoftDeletableEntity {

    public static final String DEFAULT_ORDER =
            "HEAD_TO_HEAD,POINT_DIFFERENTIAL,POINTS_FOR,COIN_FLIP";

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "event_id", nullable = false)
    private TournamentEvent event;

    @Column(name = "tiebreaker_order", nullable = false, length = 255)
    @Builder.Default
    private String tiebreakerOrder = DEFAULT_ORDER;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    /**
     * Parses {@link #tiebreakerOrder} into an ordered list of enum values,
     * ignoring unknown or blank tokens so a bad write can never poison the
     * recompute.
     */
    @Transient
    public List<TiebreakerType> getTiebreakerOrderList() {
        String raw = tiebreakerOrder == null ? "" : tiebreakerOrder;
        if (raw.isBlank()) {
            return Collections.emptyList();
        }
        return Arrays.stream(raw.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(s -> {
                    try { return TiebreakerType.valueOf(s); }
                    catch (IllegalArgumentException ex) { return null; }
                })
                .filter(t -> t != null)
                .collect(Collectors.toList());
    }

    public void setTiebreakerOrderList(List<TiebreakerType> order) {
        this.tiebreakerOrder = order == null || order.isEmpty()
                ? ""
                : order.stream().map(Enum::name).collect(Collectors.joining(","));
    }
}
