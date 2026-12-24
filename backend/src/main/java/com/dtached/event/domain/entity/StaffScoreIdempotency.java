package com.dtached.event.domain.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Deduplicates staff score POSTs (plan C.2 / issue #739). Keys are scoped
 * to a user so two referees can use overlapping values without collision.
 * See V92__staff_score_idempotency.sql.
 */
@Entity
@Table(name = "staff_score_idempotency")
@IdClass(StaffScoreIdempotency.Key.class)
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StaffScoreIdempotency {

    @Id
    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Id
    @Column(name = "\"key\"", nullable = false, length = 100)
    private String key;

    @Column(name = "game_id", nullable = false)
    private Long gameId;

    @Column(name = "request_hash", nullable = false, length = 64)
    private String requestHash;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @EqualsAndHashCode
    public static class Key implements Serializable {
        private Long userId;
        private String key;

        public Key() {}
        public Key(Long userId, String key) { this.userId = userId; this.key = key; }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof Key k)) return false;
            return Objects.equals(userId, k.userId) && Objects.equals(key, k.key);
        }
        @Override
        public int hashCode() { return Objects.hash(userId, key); }
    }
}
