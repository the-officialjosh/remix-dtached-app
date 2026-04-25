package com.dtached.event.infrastructure.repository;

import com.dtached.event.domain.entity.Game;
import com.dtached.event.domain.entity.GameStatusHistory;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.event.domain.enums.GameStatus;
import com.dtached.team.domain.entity.Team;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link DataJpaTest} slice for the A.6 game status lifecycle audit
 * (issue #728). Verifies that {@link GameStatusHistoryRepository#save}
 * persists the columns the V82 schema declares — {@code from_status},
 * {@code to_status}, {@code changed_by_user_id}, {@code reason} — and that
 * {@link GameStatusHistoryRepository#findByGameIdOrderByCreatedAtDesc}
 * returns the rows newest first (drives the public/admin status timeline
 * in A.7).
 *
 * <p>Flyway is disabled per CLAUDE.md guidance — V82/V118 use PostgreSQL
 * syntax that H2 rejects. Schema is rebuilt from entities via
 * {@code create-drop}.
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class GameStatusHistoryRepositoryTest {

    @Autowired private TestEntityManager em;
    @Autowired private GameStatusHistoryRepository repository;

    private Game persistGame() {
        TournamentEvent event = em.persist(TournamentEvent.builder()
                .name("Spring Cup")
                .startDate(LocalDate.now().plusDays(7))
                .endDate(LocalDate.now().plusDays(8))
                .build());
        Team home = em.persist(Team.builder().name("Alpha").build());
        Team away = em.persist(Team.builder().name("Beta").build());
        return em.persist(Game.builder()
                .event(event)
                .homeTeam(home)
                .awayTeam(away)
                .status(GameStatus.SCHEDULED.name())
                .build());
    }

    @Test
    void save_persistsAllAuditColumns() {
        Game game = persistGame();

        GameStatusHistory entry = GameStatusHistory.builder()
                .game(game)
                .fromStatus(GameStatus.SCHEDULED.name())
                .toStatus(GameStatus.LIVE.name())
                .changedByUserId(42L)
                .reason("kick-off whistle")
                .build();

        GameStatusHistory saved = repository.saveAndFlush(entry);
        em.clear();

        GameStatusHistory reloaded = repository.findById(saved.getId()).orElseThrow();
        assertThat(reloaded.getFromStatus()).isEqualTo("SCHEDULED");
        assertThat(reloaded.getToStatus()).isEqualTo("LIVE");
        assertThat(reloaded.getChangedByUserId()).isEqualTo(42L);
        assertThat(reloaded.getReason()).isEqualTo("kick-off whistle");
        assertThat(reloaded.getCreatedAt()).isNotNull();
        assertThat(reloaded.getGame().getId()).isEqualTo(game.getId());
    }

    @Test
    void save_allowsNullFromStatusForInitialAudit() {
        // The V82 schema declares from_status as nullable so the very first
        // history row (when an external system seeds a game directly to LIVE)
        // can record a "null → LIVE" jump without violating NOT NULL.
        Game game = persistGame();

        GameStatusHistory entry = GameStatusHistory.builder()
                .game(game)
                .fromStatus(null)
                .toStatus(GameStatus.LIVE.name())
                .changedByUserId(7L)
                .reason("seeded directly to LIVE")
                .build();

        GameStatusHistory saved = repository.saveAndFlush(entry);
        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getFromStatus()).isNull();
        assertThat(saved.getToStatus()).isEqualTo("LIVE");
    }

    @Test
    void findByGameIdOrderByCreatedAtDesc_returnsNewestFirst() throws InterruptedException {
        Game game = persistGame();

        repository.saveAndFlush(GameStatusHistory.builder()
                .game(game)
                .fromStatus(GameStatus.SCHEDULED.name())
                .toStatus(GameStatus.LIVE.name())
                .changedByUserId(1L)
                .reason("first")
                .build());
        // Force a clock gap so created_at ordering is deterministic on H2.
        Thread.sleep(10);
        repository.saveAndFlush(GameStatusHistory.builder()
                .game(game)
                .fromStatus(GameStatus.LIVE.name())
                .toStatus(GameStatus.HALFTIME.name())
                .changedByUserId(1L)
                .reason("second")
                .build());
        Thread.sleep(10);
        repository.saveAndFlush(GameStatusHistory.builder()
                .game(game)
                .fromStatus(GameStatus.HALFTIME.name())
                .toStatus(GameStatus.FINAL.name())
                .changedByUserId(1L)
                .reason("third")
                .build());

        em.clear();

        List<GameStatusHistory> rows =
                repository.findByGameIdOrderByCreatedAtDesc(game.getId());

        assertThat(rows).hasSize(3);
        assertThat(rows.get(0).getReason()).isEqualTo("third");
        assertThat(rows.get(1).getReason()).isEqualTo("second");
        assertThat(rows.get(2).getReason()).isEqualTo("first");
    }
}
