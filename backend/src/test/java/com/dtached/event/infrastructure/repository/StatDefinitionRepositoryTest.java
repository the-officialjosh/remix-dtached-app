package com.dtached.event.infrastructure.repository;

import com.dtached.event.domain.entity.StatDefinition;
import com.dtached.event.domain.enums.StatAggregateType;
import com.dtached.event.domain.enums.StatSide;
import com.dtached.event.domain.enums.StatSportFormat;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.TestPropertySource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Canonical {@link DataJpaTest} for {@link StatDefinitionRepository}.
 *
 * <p>Validates the three query methods: {@code findByCode}, {@code findBySportFormat},
 * and {@code findBySportFormatAndSide}. StatDefinition is immutable seed data
 * seeded by Flyway V88.
 *
 * <p>Flyway is disabled via {@code @TestPropertySource} so Hibernate can build
 * the schema from entities against H2 — the production Flyway migrations use
 * PostgreSQL-only syntax that H2 rejects.
 *
 * <p>References issue #741 — Tournament v2 E.1.
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class StatDefinitionRepositoryTest {

    @Autowired private TestEntityManager em;
    @Autowired private StatDefinitionRepository repository;

    @Test
    void findByCode_returnsStatDefinitionForMatchingCode() {
        StatDefinition stat = em.persist(StatDefinition.builder()
                .code("7v7_passing_td")
                .label("Passing TD")
                .sportFormat(StatSportFormat.SEVEN_V_SEVEN)
                .side(StatSide.OFFENSIVE)
                .aggregateType(StatAggregateType.SUM)
                .build());

        em.flush();
        em.clear();

        var found = repository.findByCode("7v7_passing_td");

        assertThat(found).isPresent();
        assertThat(found.get().getId()).isEqualTo(stat.getId());
        assertThat(found.get().getLabel()).isEqualTo("Passing TD");
    }

    @Test
    void findByCode_returnsEmptyForUnknownCode() {
        em.persist(StatDefinition.builder()
                .code("7v7_passing_td")
                .label("Passing TD")
                .sportFormat(StatSportFormat.SEVEN_V_SEVEN)
                .side(StatSide.OFFENSIVE)
                .aggregateType(StatAggregateType.SUM)
                .build());

        em.flush();
        em.clear();

        var found = repository.findByCode("nonexistent_code");

        assertThat(found).isEmpty();
    }

    @Test
    void findBySportFormat_returnsAllStatsForFormat() {
        StatDefinition stat1 = em.persist(StatDefinition.builder()
                .code("7v7_passing_td")
                .label("Passing TD")
                .sportFormat(StatSportFormat.SEVEN_V_SEVEN)
                .side(StatSide.OFFENSIVE)
                .aggregateType(StatAggregateType.SUM)
                .build());

        StatDefinition stat2 = em.persist(StatDefinition.builder()
                .code("7v7_sack")
                .label("Sack")
                .sportFormat(StatSportFormat.SEVEN_V_SEVEN)
                .side(StatSide.DEFENSIVE)
                .aggregateType(StatAggregateType.SUM)
                .build());

        em.persist(StatDefinition.builder()
                .code("5v5girls_passing_td")
                .label("Passing TD")
                .sportFormat(StatSportFormat.FIVE_V_FIVE_GIRLS_FLAG)
                .side(StatSide.OFFENSIVE)
                .aggregateType(StatAggregateType.SUM)
                .build());

        em.flush();
        em.clear();

        List<StatDefinition> found = repository.findBySportFormat(StatSportFormat.SEVEN_V_SEVEN);

        assertThat(found).hasSize(2);
        assertThat(found).extracting(StatDefinition::getId)
                .containsExactlyInAnyOrder(stat1.getId(), stat2.getId());
    }

    @Test
    void findBySportFormat_returnsEmptyForFormatWithNoStats() {
        em.persist(StatDefinition.builder()
                .code("7v7_passing_td")
                .label("Passing TD")
                .sportFormat(StatSportFormat.SEVEN_V_SEVEN)
                .side(StatSide.OFFENSIVE)
                .aggregateType(StatAggregateType.SUM)
                .build());

        em.flush();
        em.clear();

        List<StatDefinition> found = repository.findBySportFormat(StatSportFormat.FIVE_V_FIVE_GIRLS_FLAG);

        assertThat(found).isEmpty();
    }

    @Test
    void findBySportFormatAndSide_returnsStatsForFormatAndSide() {
        StatDefinition offensive = em.persist(StatDefinition.builder()
                .code("7v7_passing_td")
                .label("Passing TD")
                .sportFormat(StatSportFormat.SEVEN_V_SEVEN)
                .side(StatSide.OFFENSIVE)
                .aggregateType(StatAggregateType.SUM)
                .build());

        StatDefinition defensive = em.persist(StatDefinition.builder()
                .code("7v7_sack")
                .label("Sack")
                .sportFormat(StatSportFormat.SEVEN_V_SEVEN)
                .side(StatSide.DEFENSIVE)
                .aggregateType(StatAggregateType.SUM)
                .build());

        em.persist(StatDefinition.builder()
                .code("7v7_receiving_td")
                .label("Receiving TD")
                .sportFormat(StatSportFormat.SEVEN_V_SEVEN)
                .side(StatSide.OFFENSIVE)
                .aggregateType(StatAggregateType.SUM)
                .build());

        em.flush();
        em.clear();

        List<StatDefinition> found = repository.findBySportFormatAndSide(
                StatSportFormat.SEVEN_V_SEVEN, StatSide.OFFENSIVE);

        assertThat(found).hasSize(2);
        assertThat(found).extracting(StatDefinition::getId)
                .contains(offensive.getId());
        assertThat(found).extracting(StatDefinition::getId)
                .doesNotContain(defensive.getId());
    }

    @Test
    void findBySportFormatAndSide_returnsEmptyForUnmatchedCombination() {
        em.persist(StatDefinition.builder()
                .code("7v7_passing_td")
                .label("Passing TD")
                .sportFormat(StatSportFormat.SEVEN_V_SEVEN)
                .side(StatSide.OFFENSIVE)
                .aggregateType(StatAggregateType.SUM)
                .build());

        em.flush();
        em.clear();

        List<StatDefinition> found = repository.findBySportFormatAndSide(
                StatSportFormat.SEVEN_V_SEVEN, StatSide.SPECIAL);

        assertThat(found).isEmpty();
    }
}
