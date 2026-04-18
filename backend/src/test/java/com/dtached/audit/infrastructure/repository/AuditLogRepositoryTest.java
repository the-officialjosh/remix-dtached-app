package com.dtached.audit.infrastructure.repository;

import com.dtached.audit.domain.entity.AuditLog;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import com.dtached.team.domain.entity.Team;
import com.dtached.player.domain.entity.Player;

/**
 * {@link DataJpaTest} for {@link AuditLogRepository}.
 *
 * <p>Validates the custom JPQL queries {@link AuditLogRepository#findDeleted}
 * and {@link AuditLogRepository#findDeletedByType} filter correctly by
 * {@code action = 'DELETE'} and optionally by {@code entityType}.
 *
 * <p>Flyway is disabled via {@code @TestPropertySource} so Hibernate can build
 * the schema from entities against H2. The {@code previousData} JSONB field is
 * left null to avoid H2 compatibility issues.
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class AuditLogRepositoryTest {

    @Autowired private TestEntityManager em;
    @Autowired private AuditLogRepository repository;

    @Test
    void findDeleted_returnsOnlyDeleteActions() {
        LocalDateTime now = LocalDateTime.now();

        // Create 2 DELETE actions with different entity types
        AuditLog deletePlayer = em.persist(AuditLog.builder()
                .entityType("Player")
                .entityId(1L)
                .action("DELETE")
                .performedBy(100L)
                .description("Deleted player")
                .createdAt(now)
                .build());

        AuditLog deleteTeam = em.persist(AuditLog.builder()
                .entityType("Team")
                .entityId(2L)
                .action("DELETE")
                .performedBy(100L)
                .description("Deleted team")
                .createdAt(now.minusMinutes(1))
                .build());

        // Create 1 CREATE action
        AuditLog createEvent = em.persist(AuditLog.builder()
                .entityType("Event")
                .entityId(3L)
                .action("CREATE")
                .performedBy(100L)
                .description("Created event")
                .createdAt(now.minusMinutes(2))
                .build());

        em.flush();
        em.clear();

        Pageable pageRequest = PageRequest.of(0, 10);
        Page<AuditLog> results = repository.findDeleted(pageRequest);

        assertThat(results)
                .hasSize(2)
                .extracting("id")
                .contains(deletePlayer.getId(), deleteTeam.getId());
        assertThat(results)
                .noneMatch(log -> log.getId().equals(createEvent.getId()));
    }

    @Test
    void findDeletedByType_filtersDeletesByEntityType() {
        LocalDateTime now = LocalDateTime.now();

        // Create DELETE logs for different entity types
        AuditLog deletePlayer = em.persist(AuditLog.builder()
                .entityType("Player")
                .entityId(1L)
                .action("DELETE")
                .performedBy(100L)
                .description("Deleted player")
                .createdAt(now)
                .build());

        AuditLog deleteTeam = em.persist(AuditLog.builder()
                .entityType("Team")
                .entityId(2L)
                .action("DELETE")
                .performedBy(100L)
                .description("Deleted team")
                .createdAt(now.minusMinutes(1))
                .build());

        em.flush();
        em.clear();

        Pageable pageRequest = PageRequest.of(0, 10);
        Page<AuditLog> results = repository.findDeletedByType("Player", pageRequest);

        assertThat(results)
                .hasSize(1)
                .extracting("id")
                .contains(deletePlayer.getId());
        assertThat(results)
                .noneMatch(log -> log.getId().equals(deleteTeam.getId()));
    }

    @Test
    void findDeleted_returnsEmptyWhenNoDeletes() {
        LocalDateTime now = LocalDateTime.now();

        // Create only CREATE and UPDATE actions
        em.persist(AuditLog.builder()
                .entityType("Player")
                .entityId(1L)
                .action("CREATE")
                .performedBy(100L)
                .description("Created player")
                .createdAt(now)
                .build());

        em.persist(AuditLog.builder()
                .entityType("Team")
                .entityId(2L)
                .action("UPDATE")
                .performedBy(100L)
                .description("Updated team")
                .createdAt(now.minusMinutes(1))
                .build());

        em.flush();
        em.clear();

        Pageable pageRequest = PageRequest.of(0, 10);
        Page<AuditLog> results = repository.findDeleted(pageRequest);

        assertThat(results).isEmpty();
    }
}
