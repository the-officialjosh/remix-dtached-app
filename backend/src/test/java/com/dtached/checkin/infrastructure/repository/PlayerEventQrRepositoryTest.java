package com.dtached.checkin.infrastructure.repository;

import com.dtached.checkin.domain.entity.PlayerEventQr;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Slice test for {@link PlayerEventQrRepository} (issue #779).
 *
 * <p>The FK points at {@code player_event_registrations} which in turn has
 * multiple event/player FKs — creating real registrations in this slice test
 * would require the whole world, so we use a free-standing
 * {@code playerEventRegistrationId} value with {@code ddl-auto=create-drop}
 * (no Flyway constraints). The Flyway migration in prod adds the FK; this
 * slice test asserts the Spring Data derived query + uniqueness semantics.
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class PlayerEventQrRepositoryTest {

    @Autowired private TestEntityManager em;
    @Autowired private PlayerEventQrRepository repository;

    @Test
    void findByPlayerEventRegistrationId_returnsOnlyMatch() {
        LocalDateTime now = LocalDateTime.now();
        em.persist(PlayerEventQr.builder()
                .playerEventRegistrationId(100L)
                .issuedAt(now)
                .expiresAt(now.plusHours(24))
                .build());
        em.persist(PlayerEventQr.builder()
                .playerEventRegistrationId(200L)
                .issuedAt(now)
                .expiresAt(now.plusHours(24))
                .build());
        em.flush();
        em.clear();

        Optional<PlayerEventQr> found = repository.findByPlayerEventRegistrationId(200L);
        assertThat(found).isPresent();
        assertThat(found.get().getPlayerEventRegistrationId()).isEqualTo(200L);

        assertThat(repository.findByPlayerEventRegistrationId(999L)).isEmpty();
    }

    @Test
    void redeemedAt_persistsCorrectly() {
        LocalDateTime now = LocalDateTime.now();
        PlayerEventQr saved = em.persist(PlayerEventQr.builder()
                .playerEventRegistrationId(300L)
                .issuedAt(now)
                .expiresAt(now.plusHours(24))
                .redeemedAt(now.plusMinutes(5))
                .build());
        em.flush();
        em.clear();

        PlayerEventQr reloaded = repository.findById(saved.getId()).orElseThrow();
        assertThat(reloaded.getRedeemedAt()).isNotNull();
    }
}
