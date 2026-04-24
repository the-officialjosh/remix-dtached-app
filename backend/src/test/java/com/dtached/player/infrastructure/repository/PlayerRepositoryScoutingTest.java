package com.dtached.player.infrastructure.repository;

import com.dtached.player.domain.entity.Player;
import com.dtached.team.domain.entity.Team;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.TestPropertySource;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Slice test for the custom JOIN FETCH query used by the public scouting
 * share endpoint ({@code /api/public/scouting/{slug}}). Verifies that
 * {@code team} is initialized without a post-transaction lazy load —
 * {@link Hibernate#isInitialized} avoids the transparent lazy read that
 * masks a dropped fetch under {@code @DataJpaTest}.
 *
 * <p>References issue #773 — Tournament v2 F.7.
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class PlayerRepositoryScoutingTest {

    @Autowired private TestEntityManager em;
    @Autowired private PlayerRepository repository;

    @Test
    void findByScoutingSlugHydrated_returnsPlayerWithTeamInitialized() {
        Team team = em.persist(Team.builder().name("Bandits").build());
        Player p = em.persist(Player.builder()
                .firstName("Ava")
                .lastName("One")
                .scoutingSlug("ava-one-2028")
                .graduationYear(2028)
                .team(team)
                .build());
        em.flush();
        em.clear();

        Optional<Player> found = repository.findByScoutingSlugHydrated("ava-one-2028");

        assertThat(found).isPresent();
        assertThat(found.get().getId()).isEqualTo(p.getId());
        assertThat(found.get().getGraduationYear()).isEqualTo(2028);
        assertThat(Hibernate.isInitialized(found.get().getTeam())).isTrue();
    }

    @Test
    void findByScoutingSlugHydrated_returnsEmptyForUnknownSlug() {
        assertThat(repository.findByScoutingSlugHydrated("does-not-exist")).isEmpty();
    }
}
