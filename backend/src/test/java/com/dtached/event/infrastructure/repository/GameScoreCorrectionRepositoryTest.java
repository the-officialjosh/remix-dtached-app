package com.dtached.event.infrastructure.repository;

import com.dtached.auth.domain.entity.User;
import com.dtached.event.domain.entity.Game;
import com.dtached.event.domain.entity.GameScoreCorrection;
import com.dtached.team.domain.entity.Team;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.TestPropertySource;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Plan C.11 / #805 — verifies the derived-query contracts on
 * {@link GameScoreCorrectionRepository}. Flyway is disabled so Hibernate
 * can build the schema from entities against H2.
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class GameScoreCorrectionRepositoryTest {

    @Autowired private TestEntityManager em;
    @Autowired private GameScoreCorrectionRepository repository;

    @Test
    void findByCorrectedByIdAndIdempotencyKey_hitsUniqueScope() {
        User alice = em.persist(User.builder().email("alice@test").build());
        User bob = em.persist(User.builder().email("bob@test").build());
        Team home = em.persist(Team.builder().name("H").build());
        Team away = em.persist(Team.builder().name("A").build());
        Game game = em.persist(Game.builder().homeTeam(home).awayTeam(away).build());

        repository.save(GameScoreCorrection.builder()
                .game(game).correctedBy(alice)
                .previousHomeScore(14).previousAwayScore(7)
                .newHomeScore(13).newAwayScore(7)
                .reason("r").idempotencyKey("shared-key").build());
        repository.save(GameScoreCorrection.builder()
                .game(game).correctedBy(bob)
                .previousHomeScore(13).previousAwayScore(7)
                .newHomeScore(12).newAwayScore(7)
                .reason("r").idempotencyKey("shared-key").build());

        Optional<GameScoreCorrection> aliceRow =
                repository.findByCorrectedBy_IdAndIdempotencyKey(alice.getId(), "shared-key");
        Optional<GameScoreCorrection> bobRow =
                repository.findByCorrectedBy_IdAndIdempotencyKey(bob.getId(), "shared-key");

        assertThat(aliceRow).isPresent();
        assertThat(aliceRow.get().getNewHomeScore()).isEqualTo(13);
        assertThat(bobRow).isPresent();
        assertThat(bobRow.get().getNewHomeScore()).isEqualTo(12);
    }

    @Test
    void findByGameIdOrderByCreatedAtDesc_returnsNewestFirst() {
        User user = em.persist(User.builder().email("u@test").build());
        Team home = em.persist(Team.builder().name("H").build());
        Team away = em.persist(Team.builder().name("A").build());
        Game game = em.persist(Game.builder().homeTeam(home).awayTeam(away).build());

        GameScoreCorrection first = repository.save(GameScoreCorrection.builder()
                .game(game).correctedBy(user)
                .previousHomeScore(14).previousAwayScore(7)
                .newHomeScore(13).newAwayScore(7)
                .reason("first").idempotencyKey("k1").build());
        GameScoreCorrection second = repository.save(GameScoreCorrection.builder()
                .game(game).correctedBy(user)
                .previousHomeScore(13).previousAwayScore(7)
                .newHomeScore(13).newAwayScore(8)
                .reason("second").idempotencyKey("k2").build());

        List<GameScoreCorrection> rows = repository.findByGame_IdOrderByCreatedAtDesc(game.getId());

        assertThat(rows).extracting(GameScoreCorrection::getId)
                .containsExactly(second.getId(), first.getId());
    }
}
