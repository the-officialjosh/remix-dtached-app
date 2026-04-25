package com.dtached.event.domain.entity;

import com.dtached.event.domain.enums.BracketType;
import com.dtached.shared.domain.entity.SoftDeletableEntity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.util.ArrayList;
import java.util.List;

/**
 * An elimination bracket belonging to a single tournament event.
 *
 * <p>One event may have up to three brackets: a SINGLE_ELIM or DOUBLE_ELIM main
 * bracket plus an optional CONSOLATION bracket.  Bracket nodes are managed via
 * the {@link BracketNode} entity.  Soft-delete semantics (deleted_at,
 * {@code @SQLRestriction}) are inherited from {@link SoftDeletableEntity}.
 *
 * <p>Issue #756 — Tournament v2 B.7.
 */
@Entity
@Table(name = "bracket")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public class Bracket extends SoftDeletableEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "event_id", nullable = false)
    private TournamentEvent event;

    @Enumerated(EnumType.STRING)
    @Column(name = "bracket_type", nullable = false, length = 16)
    private BracketType bracketType;

    @OneToMany(mappedBy = "bracket", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<BracketNode> nodes = new ArrayList<>();
}
