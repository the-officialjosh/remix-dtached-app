package com.dtached.media.infrastructure.repository;

import com.dtached.media.domain.entity.HighlightLabel;
import com.dtached.media.domain.entity.Media;
import com.dtached.media.domain.entity.PlayerHighlight;
import com.dtached.player.domain.entity.Player;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Slice test for {@link PlayerHighlightRepository} — issue #798.
 *
 * <p>Flyway disabled because earlier migrations use Postgres-only SQL (BIGSERIAL,
 * partial indexes) that H2 rejects — Hibernate builds schema from entities.
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class PlayerHighlightRepositoryTest {

    @Autowired private TestEntityManager em;
    @Autowired private PlayerHighlightRepository repository;

    @Test
    void findByPlayer_featuredFirstThenOrderIndex() {
        Player player = em.persist(Player.builder().firstName("Jane").lastName("Doe").build());
        Media m1 = em.persist(Media.builder().url("https://cdn/1.jpg").build());
        Media m2 = em.persist(Media.builder().url("https://cdn/2.jpg").build());
        Media m3 = em.persist(Media.builder().url("https://cdn/3.jpg").build());

        em.persist(PlayerHighlight.builder()
                .player(player).media(m1).isFeatured(false).orderIndex(0).build());
        em.persist(PlayerHighlight.builder()
                .player(player).media(m2).isFeatured(true).orderIndex(5).build());
        em.persist(PlayerHighlight.builder()
                .player(player).media(m3).isFeatured(true).orderIndex(1).build());

        em.flush();
        em.clear();

        List<PlayerHighlight> result =
                repository.findByPlayer_IdOrderByIsFeaturedDescOrderIndexAsc(player.getId());

        assertThat(result).hasSize(3);
        assertThat(result.get(0).getIsFeatured()).isTrue();
        assertThat(result.get(0).getOrderIndex()).isEqualTo(1);
        assertThat(result.get(1).getIsFeatured()).isTrue();
        assertThat(result.get(1).getOrderIndex()).isEqualTo(5);
        assertThat(result.get(2).getIsFeatured()).isFalse();
    }

    @Test
    void softDelete_rowHiddenBySqlRestriction() {
        Player player = em.persist(Player.builder().firstName("A").lastName("B").build());
        Media m = em.persist(Media.builder().url("https://cdn/x.jpg").build());
        PlayerHighlight h = em.persist(PlayerHighlight.builder()
                .player(player).media(m).label(HighlightLabel.GAME_WINNER)
                .isFeatured(false).orderIndex(0).build());

        h.setDeletedAt(LocalDateTime.now());
        em.persist(h);
        em.flush();
        em.clear();

        assertThat(repository.findByPlayer_IdOrderByIsFeaturedDescOrderIndexAsc(player.getId()))
                .isEmpty();
    }

    @Test
    void existsByPlayerAndMedia_detectsDuplicate() {
        Player player = em.persist(Player.builder().firstName("C").lastName("D").build());
        Media m = em.persist(Media.builder().url("https://cdn/y.jpg").build());
        em.persist(PlayerHighlight.builder()
                .player(player).media(m).isFeatured(false).orderIndex(0).build());
        em.flush();

        assertThat(repository.existsByPlayer_IdAndMedia_Id(player.getId(), m.getId())).isTrue();
        assertThat(repository.existsByPlayer_IdAndMedia_Id(player.getId(), 9999L)).isFalse();
    }
}
