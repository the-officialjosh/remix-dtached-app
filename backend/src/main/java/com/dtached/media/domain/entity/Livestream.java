package com.dtached.media.domain.entity;

import com.dtached.event.domain.entity.Game;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.shared.domain.entity.BaseEntity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "livestreams")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@SuperBuilder
public class Livestream extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "game_id")
    private Game game;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "event_id")
    private TournamentEvent event;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private LivestreamProvider provider;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String url;

    @Column(length = 200)
    private String title;

    @Column(name = "starts_at")
    private LocalDateTime startsAt;

    @Column(name = "is_live", nullable = false)
    @Builder.Default
    private Boolean isLive = false;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    @Builder.Default
    private LivestreamStatus status = LivestreamStatus.SCHEDULED;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
