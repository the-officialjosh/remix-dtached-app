package com.dtached.event.domain.entity;

import com.dtached.shared.domain.entity.BaseEntity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;

@Entity
@Table(name = "fields")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@SuperBuilder
public class Field extends BaseEntity {

    @Column(nullable = false)
    private String name;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "event_id")
    private TournamentEvent event;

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
}
