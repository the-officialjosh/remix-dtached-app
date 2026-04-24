package com.dtached.registration.application.eligibility.config.repository;

import com.dtached.registration.application.eligibility.config.EligibilityRuleType;
import com.dtached.registration.application.eligibility.config.EventEligibilityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Slice test for {@link EventEligibilityConfigRepository} derived queries
 * and the {@code @SQLRestriction} soft-delete filter (issue #885 H.11).
 *
 * <p>Flyway is disabled so Hibernate can build the schema from entities
 * against H2 — the V99 migration uses PostgreSQL-only syntax.
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class EventEligibilityConfigRepositoryTest {

    @Autowired private TestEntityManager em;
    @Autowired private EventEligibilityConfigRepository repository;

    private EventEligibilityConfig row(long eventId, EligibilityRuleType type, boolean enabled, String value) {
        return EventEligibilityConfig.builder()
                .eventId(eventId)
                .ruleType(type)
                .enabled(enabled)
                .value(value)
                .build();
    }

    @Test
    void findByEventIdAndRuleType_returnsMatch() {
        em.persist(row(1L, EligibilityRuleType.REQUIRE_PAYMENT, false, null));
        em.persist(row(1L, EligibilityRuleType.MIN_AGE, true, "18"));
        em.flush();
        em.clear();

        Optional<EventEligibilityConfig> found =
                repository.findByEventIdAndRuleType(1L, EligibilityRuleType.REQUIRE_PAYMENT);
        assertThat(found).isPresent();
        assertThat(found.get().getEnabled()).isFalse();
    }

    @Test
    void findAllByEventId_returnsEveryActiveOverride() {
        em.persist(row(1L, EligibilityRuleType.REQUIRE_PAYMENT, false, null));
        em.persist(row(1L, EligibilityRuleType.MIN_AGE, true, "18"));
        em.persist(row(2L, EligibilityRuleType.REQUIRE_PAYMENT, true, null));
        em.flush();
        em.clear();

        List<EventEligibilityConfig> overrides = repository.findAllByEventId(1L);
        assertThat(overrides).hasSize(2);
        assertThat(overrides).extracting(EventEligibilityConfig::getRuleType)
                .containsExactlyInAnyOrder(
                        EligibilityRuleType.REQUIRE_PAYMENT,
                        EligibilityRuleType.MIN_AGE);
    }

    @Test
    void softDeletedRow_isHiddenByRestriction() {
        EventEligibilityConfig row = em.persist(row(1L, EligibilityRuleType.REQUIRE_PAYMENT, false, null));
        em.flush();

        row.setDeletedAt(LocalDateTime.now());
        em.persist(row);
        em.flush();
        em.clear();

        assertThat(repository.findByEventIdAndRuleType(1L, EligibilityRuleType.REQUIRE_PAYMENT)).isEmpty();
        assertThat(repository.findAllByEventId(1L)).isEmpty();
    }
}
