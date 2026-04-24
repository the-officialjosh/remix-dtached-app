package com.dtached.media.domain.entity;

import com.dtached.shared.domain.entity.BaseEntity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;
import com.dtached.auth.domain.entity.User;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.team.domain.entity.Team;
import com.dtached.player.domain.entity.Player;

@Entity
@Table(name = "media")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@SuperBuilder
public class Media extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "player_id")
    private Player player;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "team_id")
    private Team team;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "uploaded_by")
    private User uploadedBy;

    @Column(nullable = false)
    private String url;

    @Column(nullable = false)
    @Builder.Default
    private String type = "photo";

    @Column(name = "is_premium", nullable = false)
    @Builder.Default
    private Boolean isPremium = false;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "event_id")
    private TournamentEvent event;

    private String caption;

    @Column(length = 200)
    private String album;

    @Column(length = 500)
    private String tags;

    /**
     * Domain-event timestamp: the instant this media file was uploaded (distinct from
     * {@link com.dtached.shared.domain.entity.BaseEntity#createdAt}).
     *
     * <p>Although for media the two timestamps are typically close together, {@code uploadedAt}
     * reflects the completion of the upload process and is exposed to the UI as the "uploaded"
     * label, whereas {@code createdAt} (inherited from {@link BaseEntity}) records when the
     * database row was created.  Keeping them separate allows future workflows (e.g. bulk
     * import where rows are pre-created) without misleading users about when a file arrived.
     */
    @Column(name = "uploaded_at")
    @Builder.Default
    private LocalDateTime uploadedAt = LocalDateTime.now();

    /** Publication state for this media record. Defaults to DRAFT on creation. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private MediaVisibility visibility = MediaVisibility.DRAFT;

    /** Timestamp set when this media transitions to PUBLIC; null while DRAFT or UNLISTED. */
    @Column(name = "published_at")
    private LocalDateTime publishedAt;
}
