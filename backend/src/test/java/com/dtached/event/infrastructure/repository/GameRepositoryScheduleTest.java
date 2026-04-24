package com.dtached.event.infrastructure.repository;

import com.dtached.event.domain.entity.Field;
import com.dtached.event.domain.entity.Game;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.team.domain.entity.Team;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * @DataJpaTest covering {@code findNonTerminalByEventAndField} and
 * {@code findNonTerminalByEvent} — asserts status and field filtering plus
 * soft-delete exclusion (implicit via @SQLRestriction on Game).
 *
 * <p>Flyway disabled because production migrations are PostgreSQL-only; Hibernate
 * builds the schema from entities against H2 instead.
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class GameRepositoryScheduleTest {

    @Autowired private TestEntityManager em;
    @Autowired private GameRepository repository;

    @Test
    void findNonTerminalByEventAndField_filtersByStatusAndField() {
        TournamentEvent event = persistEvent("Spring Cup");
        TournamentEvent other = persistEvent("Other Cup");
        Field fieldA = persistField(event, "Field A");
        Field fieldB = persistField(event, "Field B");
        Team t1 = em.persist(Team.builder().name("Alpha").build());
        Team t2 = em.persist(Team.builder().name("Bravo").build());

        Game activeOnA = persistGame(event, fieldA, t1, t2, "SCHEDULED");
        persistGame(event, fieldA, t1, t2, "FINAL");          // terminal → excluded
        persistGame(event, fieldA, t1, t2, "CANCELLED");      // terminal → excluded
        persistGame(event, fieldB, t1, t2, "LIVE");           // other field → excluded
        persistGame(other, fieldA, t1, t2, "SCHEDULED");      // other event → excluded

        em.flush();
        em.clear();

        List<Game> games = repository.findNonTerminalByEventAndField(event.getId(), fieldA.getId(), null);

        assertThat(games).hasSize(1);
        assertThat(games.get(0).getId()).isEqualTo(activeOnA.getId());
    }

    @Test
    void findNonTerminalByEventAndField_respectsExcludeGameId() {
        TournamentEvent event = persistEvent("Cup");
        Field field = persistField(event, "A");
        Team t1 = em.persist(Team.builder().name("Alpha").build());
        Team t2 = em.persist(Team.builder().name("Bravo").build());

        Game keep = persistGame(event, field, t1, t2, "SCHEDULED");
        Game skip = persistGame(event, field, t1, t2, "SCHEDULED");

        em.flush();
        em.clear();

        List<Game> games = repository.findNonTerminalByEventAndField(event.getId(), field.getId(), skip.getId());

        assertThat(games).hasSize(1);
        assertThat(games.get(0).getId()).isEqualTo(keep.getId());
    }

    @Test
    void findNonTerminalByEvent_returnsActiveGamesAcrossFields() {
        TournamentEvent event = persistEvent("Cup");
        Field fieldA = persistField(event, "A");
        Field fieldB = persistField(event, "B");
        Team t1 = em.persist(Team.builder().name("Alpha").build());
        Team t2 = em.persist(Team.builder().name("Bravo").build());

        persistGame(event, fieldA, t1, t2, "SCHEDULED");
        persistGame(event, fieldB, t1, t2, "LIVE");
        persistGame(event, fieldA, t1, t2, "FINAL"); // terminal
        persistGame(event, fieldA, t1, t2, "NO_CONTEST"); // terminal

        em.flush();
        em.clear();

        List<Game> games = repository.findNonTerminalByEvent(event.getId());

        assertThat(games).hasSize(2);
        assertThat(games).allMatch(g -> !g.getStatus().equalsIgnoreCase("FINAL")
                && !g.getStatus().equalsIgnoreCase("NO_CONTEST"));
    }

    // ── fixture helpers ────────────────────────────────────────────────
    private TournamentEvent persistEvent(String name) {
        return em.persist(TournamentEvent.builder()
                .name(name)
                .startDate(LocalDate.now().plusDays(7))
                .endDate(LocalDate.now().plusDays(8))
                .build());
    }

    private Field persistField(TournamentEvent event, String name) {
        return em.persist(Field.builder()
                .event(event)
                .name(name)
                .build());
    }

    private Game persistGame(TournamentEvent event, Field field, Team home, Team away, String status) {
        return em.persist(Game.builder()
                .event(event)
                .fieldEntity(field)
                .homeTeam(home)
                .awayTeam(away)
                .startTime(LocalDateTime.now().plusDays(1))
                .status(status)
                .build());
    }
}
