package com.dtached.media.domain.entity;

import com.dtached.shared.domain.entity.BaseEntity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

@Entity
@Table(name = "media_tags")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@SuperBuilder
public class MediaTag extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "media_id", nullable = false)
    private Media media;

    @Enumerated(EnumType.STRING)
    @Column(name = "entity_type", nullable = false, length = 32)
    private MediaTagEntityType entityType;

    @Column(name = "entity_id", nullable = false)
    private Long entityId;
}
