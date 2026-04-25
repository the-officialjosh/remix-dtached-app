package com.dtached.event.domain.entity;

import com.dtached.shared.domain.entity.SoftDeletableEntity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Physical field where games are played. Originally event-scoped via
 * {@code event_id}; Tournament v2 — A.8 (#730) added an optional venue
 * scope ({@code venue_id} + {@code field_number}) plus condition / weather
 * tracking. Both scopes coexist: legacy rows keep their {@code event_id}
 * and the new admin UI creates rows with a {@code venue_id} instead.
 */
@Entity
@Table(name = "fields")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@SuperBuilder
@SQLRestriction("deleted_at IS NULL")
@EqualsAndHashCode(of = "id", callSuper = false)
public class Field extends SoftDeletableEntity {

    @Column(nullable = false)
    private String name;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "event_id")
    private TournamentEvent event;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "venue_id")
    private Venue venue;

    @Column(name = "field_number")
    private Integer fieldNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "field_condition", length = 20)
    private FieldCondition fieldCondition;

    @Column(name = "weather_temp_celsius")
    private Integer weatherTempCelsius;

    @Column(name = "weather_humidity_pct")
    private Integer weatherHumidityPct;

    @Column(name = "last_condition_update_at")
    private LocalDateTime lastConditionUpdateAt;

    private String location;

    @Column(name = "gps_lat")
    private BigDecimal gpsLat;

    @Column(name = "gps_lng")
    private BigDecimal gpsLng;

    private Integer capacity;

    @Column(name = "surface_type")
    @Builder.Default
    private String surfaceType = "GRASS";

    @Column(nullable = false)
    @Builder.Default
    private String status = "AVAILABLE";

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
