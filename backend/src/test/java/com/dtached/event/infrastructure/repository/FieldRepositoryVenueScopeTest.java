package com.dtached.event.infrastructure.repository;

import com.dtached.event.domain.entity.Field;
import com.dtached.event.domain.entity.Venue;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.TestPropertySource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Slice tests for the venue-scoped {@link FieldRepository#findByVenueIdOrderByFieldNumberAsc}
 * finder. Verifies sort order and that soft-deleted rows drop out.
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class FieldRepositoryVenueScopeTest {

    @Autowired private TestEntityManager em;
    @Autowired private FieldRepository fieldRepository;

    @Test
    void findByVenueIdOrderByFieldNumberAsc_returnsLiveFieldsInNumberOrder() {
        Venue venue = em.persist(Venue.builder().name("V").location("L").build());

        em.persist(Field.builder().venue(venue).name("Three").fieldNumber(3).build());
        em.persist(Field.builder().venue(venue).name("One").fieldNumber(1).build());
        em.persist(Field.builder().venue(venue).name("Two").fieldNumber(2).build());

        Field deleted = em.persist(Field.builder().venue(venue).name("Gone").fieldNumber(99).build());
        deleted.setDeletedAt(java.time.LocalDateTime.now());
        em.persist(deleted);

        em.flush();
        em.clear();

        List<Field> ordered = fieldRepository.findByVenueIdOrderByFieldNumberAsc(venue.getId());

        assertThat(ordered).extracting(Field::getName).containsExactly("One", "Two", "Three");
    }
}
