package com.dtached.player.infrastructure.repository;

import com.dtached.player.domain.entity.Player;
import com.dtached.player.domain.entity.PlayerPrivacy;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.TestPropertySource;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Slice test for the D.3 public player lookups. Flyway is disabled so
 * Hibernate can build the schema against H2 — the production migrations use
 * PostgreSQL-only syntax H2 rejects.
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class PublicPlayerRepositoryTest {

    @Autowired private TestEntityManager em;
    @Autowired private PlayerRepository playerRepository;
    @Autowired private PlayerPrivacyRepository privacyRepository;

    @Test
    void findByScoutingSlug_returnsPlayer() {
        Player p = em.persist(Player.builder()
                .firstName("Lex").lastName("Owens").scoutingSlug("lex-owens-1").build());
        em.flush();
        em.clear();
        Optional<Player> found = playerRepository.findByScoutingSlug("lex-owens-1");
        assertThat(found).isPresent();
        assertThat(found.get().getId()).isEqualTo(p.getId());
    }

    @Test
    void findByScoutingSlug_returnsEmpty() {
        assertThat(playerRepository.findByScoutingSlug("none")).isEmpty();
    }

    @Test
    void findByPlayerId_onPrivacy_returnsRow() {
        Player p = em.persist(Player.builder().firstName("A").lastName("B").scoutingSlug("a-b-1").build());
        PlayerPrivacy pv = em.persist(PlayerPrivacy.builder().player(p).build());
        em.flush();
        em.clear();
        Optional<PlayerPrivacy> found = privacyRepository.findByPlayerId(p.getId());
        assertThat(found).isPresent();
        assertThat(found.get().getId()).isEqualTo(pv.getId());
        assertThat(found.get().getHideDob()).isTrue();
        assertThat(found.get().getHideCity()).isTrue();
    }
}
