package com.dtached.sponsor.domain.entity;

import com.dtached.shared.domain.entity.SoftDeletableEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * Global sponsor record. A sponsor is created once and then bound to zero or
 * more {@link SponsorPlacement} rows to appear in specific event slots.
 *
 * <p>{@code id}, {@code createdAt}, and {@code deletedAt} come from the
 * {@link SoftDeletableEntity} base. {@code updated_at} is maintained by
 * Hibernate via {@link UpdateTimestamp}.
 */
@Entity
@Table(name = "sponsor")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@SQLRestriction("deleted_at IS NULL")
public class Sponsor extends SoftDeletableEntity {

    @Column(nullable = false)
    private String name;

    @Column(name = "logo_url", length = 1024)
    private String logoUrl;

    @Column(name = "website_url", length = 1024)
    private String websiteUrl;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
