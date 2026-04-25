package com.dtached.event.infrastructure.repository;

import com.dtached.event.domain.entity.Field;
import com.dtached.event.domain.entity.Venue;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.TestPropertySource;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Slice tests for {@link VenueRepository#countFieldsPerVenue()} — proves
 * the LEFT JOIN aggregation includes venues with zero fields and counts
 * only live (non-soft-deleted) fields, since {@link Field} carries
 * {@code @SQLRestriction("deleted_at IS NULL")}.
 *
 * <p>Flyway is disabled and Hibernate builds the schema from entities
 * because the production V123 migration uses PostgreSQL-only syntax (JSONB
 * column, partial unique index) that H2 rejects.
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class VenueRepositoryTest {

    @Autowired private TestEntityManager em;
    @Autowired private VenueRepository venueRepository;

    @Test
    void countFieldsPerVenue_includesEmptyVenuesAndExcludesSoftDeletedFields() {
        Venue full = em.persist(Venue.builder()
                .name("Full Venue")
                .location("123 Park Ave")
                .build());
        Venue empty = em.persist(Venue.builder()
                .name("Empty Venue")
                .location("456 Side St")
                .build());

        em.persist(Field.builder().venue(full).name("F1").fieldNumber(1).build());
        em.persist(Field.builder().venue(full).name("F2").fieldNumber(2).build());
        Field deleted = em.persist(Field.builder().venue(full).name("F3").fieldNumber(3).build());
        deleted.setDeletedAt(java.time.LocalDateTime.now());
        em.persist(deleted);

        em.flush();
        em.clear();

        Map<Long, Long> byId = toMap(venueRepository.countFieldsPerVenue());

        assertThat(byId).containsEntry(full.getId(), 2L);
        assertThat(byId).containsEntry(empty.getId(), 0L);
    }

    private static Map<Long, Long> toMap(List<Object[]> rows) {
        return rows.stream().collect(java.util.stream.Collectors.toMap(
                r -> (Long) r[0],
                r -> (Long) r[1]));
    }
}
