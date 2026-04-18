package com.dtached.notification.domain.entity;

import com.dtached.shared.domain.entity.SoftDeletableEntity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import com.dtached.auth.domain.entity.User;

@Entity
@Table(name = "notifications")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@SuperBuilder
public class Notification extends SoftDeletableEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false)
    private String type; // TEAM_JOIN, PLAYER_JOIN, PAYMENT_REMINDER, EVENT_REMINDER, ROLE_CHANGE, SYSTEM

    @Column(nullable = false)
    private String title;

    @Column(length = 500)
    private String message;

    @Column(name = "is_read", nullable = false)
    @Builder.Default
    private Boolean isRead = false;

    @Column(name = "link")
    private String link; // optional – where to navigate on click
}
