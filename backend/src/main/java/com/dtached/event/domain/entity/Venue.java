package com.dtached.event.domain.entity;

import com.dtached.shared.domain.entity.SoftDeletableEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Physical venue (sports complex) that can host one or more {@link Field}
 * instances. Tournament v2 — A.8 (#730).
 *
 * <p>{@code amenities} is a free-form JSONB blob keyed by amenity name
 * (e.g. {@code parking}, {@code shade}, {@code restrooms}, {@code lights})
 * mapped to a boolean flag. We intentionally avoid a typed enum here so
 * new amenities can be added without a migration.
 *
 * <p>Soft-deleted via {@link SQLRestriction} on {@code deleted_at} so admin
 * UIs can hide retired venues without breaking historical Field FKs.
 */
@Entity
@Table(name = "venues")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@SQLRestriction("deleted_at IS NULL")
@EqualsAndHashCode(of = "id", callSuper = false)
public class Venue extends SoftDeletableEntity {

    @Column(nullable = false)
    private String name;

    @Column(length = 500)
    private String location;

    private Integer capacity;

    @Column(columnDefinition = "jsonb")
    @JdbcTypeCode(SqlTypes.JSON)
    private Map<String, Boolean> amenities;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
