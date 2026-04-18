package com.dtached.coach.domain.entity;

import com.dtached.shared.domain.entity.BaseEntity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;
import com.dtached.auth.domain.entity.User;

@Entity
@Table(name = "coach_applications")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@SuperBuilder
public class CoachApplication extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @Column(name = "full_name", nullable = false)
    private String fullName;

    @Column(nullable = false)
    private String email;

    private String phone;

    @Column(name = "team_name")
    private String teamName;

    @Column(name = "league_or_org")
    private String leagueOrOrg;

    private String city;

    @Column(name = "social_or_website")
    private String socialOrWebsite;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(nullable = false)
    @Builder.Default
    private String status = "APPLIED";

    @Column(name = "admin_notes", columnDefinition = "TEXT")
    private String adminNotes;

    /**
     * Domain-event timestamp: the instant an admin reviewed this application
     * (distinct from {@link com.dtached.shared.domain.entity.BaseEntity#createdAt}).
     *
     * <p>An application row is inserted in {@code APPLIED} status — with {@code createdAt}
     * set by {@link org.hibernate.annotations.CreationTimestamp} — and {@code reviewedAt}
     * is only populated when {@link #approve()} or {@link #reject(String)} is called.
     * It remains {@code null} while the application is pending review.
     */
    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    /**
     * Approve this coach application.
     *
     * <p>Flips status to {@code APPROVED} and records the review timestamp.
     * Role-upgrade, notifications, and audit logging remain the caller's
     * responsibility (see {@link com.dtached.coach.application.service.CoachApplicationService}
     * for the surrounding transactional workflow) — this method owns only the
     * entity's own state transition.
     *
     * @throws IllegalStateException if the application is already in
     *                               {@code APPROVED} status (prevents double-
     *                               approve from resetting {@code reviewedAt}
     *                               or silently triggering downstream side-
     *                               effects a second time)
     */
    public void approve() {
        if ("APPROVED".equals(this.status)) {
            throw new IllegalStateException("Application is already approved");
        }
        this.status = "APPROVED";
        this.reviewedAt = LocalDateTime.now();
    }

    /**
     * Reject this coach application with the given admin notes.
     *
     * <p>Flips status to {@code REJECTED}, captures the rejection reason as
     * {@code adminNotes}, and records the review timestamp. A blank/null
     * reason is accepted — admins are not always obliged to supply one.
     *
     * @param reason free-form admin notes explaining the rejection; may be null
     * @throws IllegalStateException if the application is already in
     *                               {@code REJECTED} status
     */
    public void reject(String reason) {
        if ("REJECTED".equals(this.status)) {
            throw new IllegalStateException("Application is already rejected");
        }
        this.status = "REJECTED";
        this.adminNotes = reason;
        this.reviewedAt = LocalDateTime.now();
    }
}
