package com.dtached.repository;

import com.dtached.model.Payment;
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
 * {@link DataJpaTest} for {@link PaymentRepository} soft-delete behavior (#237).
 *
 * <p>Validates that the {@code @SQLRestriction("deleted_at IS NULL")} on
 * {@link Payment} causes default repository reads to exclude soft-deleted rows
 * while the row remains physically present in the database — the project's
 * canonical soft-delete pattern, now extended to payments so financial records
 * can be hidden without hard-deletion.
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
class PaymentRepositoryTest {

    @Autowired private TestEntityManager em;
    @Autowired private PaymentRepository repository;

    @Test
    void softDeletedPayment_isExcludedFromFindByUserId() {
        Payment live = em.persist(Payment.builder()
                .userId(1L)
                .amountCents(5000)
                .paymentType("PLAYER_PASS")
                .status("COMPLETED")
                .build());
        Payment dead = em.persist(Payment.builder()
                .userId(1L)
                .amountCents(5000)
                .paymentType("PLAYER_PASS")
                .status("COMPLETED")
                .deletedAt(LocalDateTime.now())
                .build());

        em.flush();
        em.clear();

        List<Payment> payments = repository.findByUserId(1L);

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
        em.persist(Payment.builder()
                .userId(1L)
                .amountCents(1000)
                .paymentType("TEAM_REG")
                .build());
        em.persist(Payment.builder()
                .userId(2L)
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
}
