package com.dtached.media.domain.entity;

import com.dtached.player.domain.entity.Player;
import com.dtached.shared.domain.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.SQLRestriction;

import java.time.LocalDateTime;

/**
 * Curated highlight linking a {@link Media} row to a {@link Player}.
 * Soft-deletable; {@code is_featured} pins a highlight to the top of the
 * player profile gallery. Issue #798 / G.6.
 */
@Entity
@Table(name = "player_highlight")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@SuperBuilder
@EqualsAndHashCode(of = "id", callSuper = false)
@SQLRestriction("deleted_at IS NULL")
public class PlayerHighlight extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "player_id", nullable = false)
    private Player player;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "media_id", nullable = false)
    private Media media;

    @Enumerated(EnumType.STRING)
    @Column(length = 40)
    private HighlightLabel label;

    @Column(name = "is_featured", nullable = false)
    @Builder.Default
    private Boolean isFeatured = false;

    @Column(name = "order_index", nullable = false)
    @Builder.Default
    private Integer orderIndex = 0;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;
}
