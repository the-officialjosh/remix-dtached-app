package com.dtached.checkin.infrastructure.repository;

import com.dtached.checkin.domain.entity.QrSigningSecret;
import com.dtached.checkin.domain.entity.QrSigningSecretStatus;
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
 * Slice test for {@link QrSigningSecretRepository} (issue #795 H.2).
 *
 * <p>The partial unique index {@code WHERE status = 'ACTIVE'} is PostgreSQL
 * syntax — H2 accepts a regular unique constraint but won't enforce the
 * partial predicate. This test therefore exercises the derived queries and
 * leaves the "one-ACTIVE" invariant to the Flyway migration + integration
 * smoke test in prod.
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class QrSigningSecretRepositoryTest {

    @Autowired private TestEntityManager em;
    @Autowired private QrSigningSecretRepository repository;

    @Test
    void findByStatus_and_findByLabel_returnCorrectRow() {
        LocalDateTime now = LocalDateTime.now();
        em.persist(QrSigningSecret.builder()
                .label("20260101-000000-primary")
                .secretValue("old-secret")
                .status(QrSigningSecretStatus.DEPRECATED)
                .activatedAt(now.minusDays(1))
                .deprecatedAt(now)
                .build());
        em.persist(QrSigningSecret.builder()
                .label("20260102-000000-primary")
                .secretValue("new-secret")
                .status(QrSigningSecretStatus.ACTIVE)
                .activatedAt(now)
                .build());
        em.flush();
        em.clear();

        Optional<QrSigningSecret> active = repository.findByStatus(QrSigningSecretStatus.ACTIVE);
        assertThat(active).isPresent();
        assertThat(active.get().getLabel()).isEqualTo("20260102-000000-primary");

        Optional<QrSigningSecret> byLabel = repository.findByLabel("20260101-000000-primary");
        assertThat(byLabel).isPresent();
        assertThat(byLabel.get().getStatus()).isEqualTo(QrSigningSecretStatus.DEPRECATED);
    }

    @Test
    void findAllByStatusIn_returnsMatches() {
        LocalDateTime now = LocalDateTime.now();
        em.persist(QrSigningSecret.builder()
                .label("a")
                .secretValue("s1")
                .status(QrSigningSecretStatus.DEPRECATED)
                .activatedAt(now.minusDays(2))
                .deprecatedAt(now.minusDays(1))
                .build());
        em.persist(QrSigningSecret.builder()
                .label("b")
                .secretValue("s2")
                .status(QrSigningSecretStatus.REVOKED)
                .activatedAt(now.minusDays(3))
                .deprecatedAt(now.minusDays(2))
                .build());
        em.persist(QrSigningSecret.builder()
                .label("c")
                .secretValue("s3")
                .status(QrSigningSecretStatus.ACTIVE)
                .activatedAt(now)
                .build());
        em.flush();
        em.clear();

        List<QrSigningSecret> deprecated = repository.findAllByStatusIn(
                List.of(QrSigningSecretStatus.DEPRECATED));
        assertThat(deprecated).hasSize(1);
        assertThat(deprecated.get(0).getLabel()).isEqualTo("a");

        List<QrSigningSecret> deprecatedOrRevoked = repository.findAllByStatusIn(
                List.of(QrSigningSecretStatus.DEPRECATED, QrSigningSecretStatus.REVOKED));
        assertThat(deprecatedOrRevoked).hasSize(2);
    }
}
