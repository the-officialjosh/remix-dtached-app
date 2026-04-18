package com.dtached.payment.infrastructure.repository;

import com.dtached.payment.infrastructure.repository.PaymentRepository;
import com.dtached.payment.domain.entity.Payment;
import com.dtached.auth.domain.entity.User;
import com.dtached.auth.domain.enums.AuthProvider;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;
import jakarta.persistence.Query;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * {@link DataJpaTest} for {@link PaymentRepository} soft-delete behavior (#237)
 * and FK integrity on the new {@code @ManyToOne} entity refs (#238).
 *
 * <p>Flyway is disabled via {@code @TestPropertySource} so Hibernate can build
 * the schema from entities against H2 — the production Flyway migrations use
 * PostgreSQL-only syntax that H2 rejects.</p>
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class PaymentRepositoryTest {

    @Autowired private TestEntityManager em;
    @Autowired private PaymentRepository repository;

    private User persistUser(String email) {
        User u = User.builder()
                .email(email)
                .authProvider(AuthProvider.LOCAL)
                .build();
        return em.persist(u);
    }

    @Test
    void softDeletedPayment_isExcludedFromFindByUserId() {
        User user = persistUser("soft-delete@example.com");
        Payment live = em.persist(Payment.builder()
                .user(user)
                .amountCents(5000)
                .paymentType("PLAYER_PASS")
                .status("COMPLETED")
                .build());
        Payment dead = em.persist(Payment.builder()
                .user(user)
                .amountCents(5000)
                .paymentType("PLAYER_PASS")
                .status("COMPLETED")
                .deletedAt(LocalDateTime.now())
                .build());

        em.flush();
        em.clear();

        List<Payment> payments = repository.findByUserId(user.getId());

        assertThat(payments)
                .as("findByUserId should exclude soft-deleted payments via @SQLRestriction")
                .hasSize(1)
                .extracting(Payment::getId)
                .containsExactly(live.getId())
                .doesNotContain(dead.getId());

        // Row is physically present in DB — bypass @SQLRestriction with native query
        Query count = em.getEntityManager()
                .createNativeQuery("SELECT COUNT(*) FROM payments WHERE deleted_at IS NOT NULL");
        Number softDeleted = (Number) count.getSingleResult();
        assertThat(softDeleted.longValue())
                .as("soft-deleted payment row must still exist in the payments table")
                .isEqualTo(1L);
    }

    @Test
    void softDeletedPayment_isExcludedFromFindAll() {
        User u1 = persistUser("find-all-1@example.com");
        User u2 = persistUser("find-all-2@example.com");
        em.persist(Payment.builder()
                .user(u1)
                .amountCents(1000)
                .paymentType("TEAM_REG")
                .build());
        em.persist(Payment.builder()
                .user(u2)
                .amountCents(2000)
                .paymentType("TEAM_REG")
                .deletedAt(LocalDateTime.now())
                .build());

        em.flush();
        em.clear();

        List<Payment> all = repository.findAll();

        assertThat(all)
                .as("findAll should exclude soft-deleted payments")
                .hasSize(1);
    }

    /**
     * FK integrity: persisting a Payment whose {@code user} points to a
     * transient (unpersisted) User must fail — the whole point of the #238
     * refactor is letting JPA + DB enforce FK rather than application code.
     */
    @Test
    void persistingPaymentWithTransientUser_fails() {
        User ghost = User.builder()
                .email("ghost@example.com")
                .authProvider(AuthProvider.LOCAL)
                .build();
        // Note: intentionally NOT persisted — this is a transient instance.

        Payment orphan = Payment.builder()
                .user(ghost)
                .amountCents(1000)
                .paymentType("PLAYER_CARD_SELF")
                .build();

        EntityManager rawEm = em.getEntityManager();
        assertThatThrownBy(() -> {
            rawEm.persist(orphan);
            rawEm.flush();
        })
                .as("JPA must refuse to persist a Payment whose user has no id yet — FK integrity")
                .isInstanceOfAny(PersistenceException.class, IllegalStateException.class);
    }
}
