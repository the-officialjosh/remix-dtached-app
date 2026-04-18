package com.dtached.notification.infrastructure.repository;

import com.dtached.notification.domain.entity.Notification;
import com.dtached.auth.domain.entity.User;
import com.dtached.auth.domain.enums.AuthProvider;
import jakarta.persistence.Query;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link DataJpaTest} for {@link NotificationRepository} soft-delete behavior (#237).
 *
 * <p>Validates that the {@code @SQLRestriction("deleted_at IS NULL")} on
 * {@link Notification} combined with the new {@code softDeleteByUserIdAndId}
 * and {@code softDeleteByUserId} custom {@code @Modifying} queries correctly
 * hide dismissed notifications from default reads while preserving the audit
 * trail in the database.
 *
 * <p>Flyway is disabled via {@code @TestPropertySource} so Hibernate can build
 * the schema from entities against H2 — the production Flyway migrations use
 * PostgreSQL-only syntax that H2 rejects.
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class NotificationRepositoryTest {

    @Autowired private TestEntityManager em;
    @Autowired private NotificationRepository repository;

    private User persistUser(String email) {
        return em.persist(User.builder()
                .email(email)
                .authProvider(AuthProvider.LOCAL)
                .build());
    }

    @Test
    void softDeleteByUserIdAndId_removesFromDefaultQueriesButKeepsRow() {
        User user = persistUser("user@test.com");

        Notification keep = em.persist(Notification.builder()
                .user(user).type("INFO").title("Keep").message("m")
                .isRead(false).createdAt(LocalDateTime.now())
                .build());
        Notification dismiss = em.persist(Notification.builder()
                .user(user).type("INFO").title("Dismiss").message("m")
                .isRead(false).createdAt(LocalDateTime.now())
                .build());

        em.flush();

        int updated = repository.softDeleteByUserIdAndId(
                user.getId(), dismiss.getId(), LocalDateTime.now());

        assertThat(updated).as("one row should be soft-deleted").isEqualTo(1);

        em.flush();
        em.clear();

        List<Notification> visible = repository.findByUserIdOrderByCreatedAtDesc(user.getId());

        assertThat(visible)
                .as("soft-deleted notification must be excluded from default reads")
                .hasSize(1)
                .extracting(Notification::getId)
                .containsExactly(keep.getId());

        // Row is physically present in DB — bypass @SQLRestriction
        Query count = em.getEntityManager()
                .createNativeQuery("SELECT COUNT(*) FROM notifications WHERE deleted_at IS NOT NULL");
        Number softDeleted = (Number) count.getSingleResult();
        assertThat(softDeleted.longValue())
                .as("dismissed notification row must still exist in the notifications table")
                .isEqualTo(1L);
    }

    @Test
    void softDeleteByUserId_soft_deletesAllNotificationsForUser() {
        User user = persistUser("bulk@test.com");
        User other = persistUser("other@test.com");

        em.persist(Notification.builder()
                .user(user).type("INFO").title("A").message("m")
                .isRead(false).createdAt(LocalDateTime.now())
                .build());
        em.persist(Notification.builder()
                .user(user).type("INFO").title("B").message("m")
                .isRead(false).createdAt(LocalDateTime.now())
                .build());
        Notification keepForOther = em.persist(Notification.builder()
                .user(other).type("INFO").title("C").message("m")
                .isRead(false).createdAt(LocalDateTime.now())
                .build());

        em.flush();

        int updated = repository.softDeleteByUserId(user.getId(), LocalDateTime.now());

        assertThat(updated).as("two rows should be soft-deleted").isEqualTo(2);

        em.flush();
        em.clear();

        assertThat(repository.findByUserIdOrderByCreatedAtDesc(user.getId()))
                .as("user's notifications should all be hidden after bulk soft-delete")
                .isEmpty();

        assertThat(repository.findByUserIdOrderByCreatedAtDesc(other.getId()))
                .as("other user's notifications must be unaffected")
                .hasSize(1)
                .extracting(Notification::getId)
                .containsExactly(keepForOther.getId());

        // Dismissed rows physically remain
        Query count = em.getEntityManager()
                .createNativeQuery("SELECT COUNT(*) FROM notifications WHERE deleted_at IS NOT NULL");
        Number softDeleted = (Number) count.getSingleResult();
        assertThat(softDeleted.longValue())
                .as("dismissed rows must remain physically present")
                .isEqualTo(2L);
    }

    @Test
    void countByUserIdAndIsReadFalse_excludesSoftDeleted() {
        User user = persistUser("count@test.com");

        em.persist(Notification.builder()
                .user(user).type("INFO").title("Live").message("m")
                .isRead(false).createdAt(LocalDateTime.now())
                .build());
        em.persist(Notification.builder()
                .user(user).type("INFO").title("Dead").message("m")
                .isRead(false).createdAt(LocalDateTime.now())
                .deletedAt(LocalDateTime.now())
                .build());

        em.flush();
        em.clear();

        long unread = repository.countByUserIdAndIsReadFalse(user.getId());

        assertThat(unread)
                .as("unread count must not include soft-deleted notifications")
                .isEqualTo(1L);
    }
}
