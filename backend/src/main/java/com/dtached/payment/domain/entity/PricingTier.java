package com.dtached.payment.domain.entity;

import com.dtached.shared.domain.entity.BaseEntity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

@Entity
@Table(name = "pricing_tiers")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @SuperBuilder
public class PricingTier extends BaseEntity {

    @Column(nullable = false, unique = true, length = 50)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "price_cents", nullable = false)
    private Integer priceCents;

    @Column(length = 3, nullable = false)
    @Builder.Default
    private String currency = "CAD";

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

}
