package com.dtached.player.infrastructure.repository;

import com.dtached.player.domain.entity.Player;
import com.dtached.player.domain.entity.ProfileReview;
import com.dtached.player.domain.enums.ProfileReviewStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Slice test for {@link ProfileReviewRepository} (issue #790).
 * Flyway disabled so Hibernate builds the schema from entities — the
 * production migrations are PostgreSQL-only.
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class ProfileReviewRepositoryTest {

    @Autowired private TestEntityManager em;
    @Autowired private ProfileReviewRepository repository;

    private Player persistPlayer(String first) {
        return em.persist(Player.builder()
                .firstName(first)
                .lastName("Tester")
                .build());
    }

    @Test
    void findByStatus_returnsOnlyMatchingRows() {
        Player a = persistPlayer("Alice");
        Player b = persistPlayer("Bob");
        em.persist(ProfileReview.builder()
                .player(a)
                .status(ProfileReviewStatus.PENDING)
                .submittedAt(LocalDateTime.now())
                .build());
        em.persist(ProfileReview.builder()
                .player(b)
                .status(ProfileReviewStatus.APPROVED)
                .submittedAt(LocalDateTime.now())
                .build());
        em.flush();
        em.clear();

        Page<ProfileReview> pending = repository.findByStatus(
                ProfileReviewStatus.PENDING, PageRequest.of(0, 10));
        assertThat(pending.getTotalElements()).isEqualTo(1);
        assertThat(pending.getContent().get(0).getPlayer().getFirstName()).isEqualTo("Alice");
    }

    @Test
    void findFirstByPlayerIdOrderBySubmittedAtDesc_returnsMostRecent() {
        Player p = persistPlayer("Carol");
        em.persist(ProfileReview.builder()
                .player(p)
                .status(ProfileReviewStatus.REJECTED)
                .submittedAt(LocalDateTime.now().minusDays(2))
                .build());
        em.persist(ProfileReview.builder()
                .player(p)
                .status(ProfileReviewStatus.PENDING)
                .submittedAt(LocalDateTime.now())
                .build());
        em.flush();
        em.clear();

        Optional<ProfileReview> latest = repository
                .findFirstByPlayerIdOrderBySubmittedAtDesc(p.getId());
        assertThat(latest).isPresent();
        assertThat(latest.get().getStatus()).isEqualTo(ProfileReviewStatus.PENDING);
    }
}
