package com.dtached.event.infrastructure.repository;

import com.dtached.event.domain.entity.EventDivision;
import com.dtached.event.domain.entity.StandingsEntry;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.team.domain.entity.Team;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link DataJpaTest} slice for {@link StandingsEntryRepository}.
 *
 * <p>Covers the custom JPQL query
 * {@link StandingsEntryRepository#findByEventIdAndTeamIdAndDivisionId} which
 * must handle {@code NULL} division correctly — a plain {@code = :param}
 * binding does not match a NULL column when the parameter is also NULL.
 *
 * <p>Flyway is disabled so Hibernate builds the schema from entities against
 * H2 — the production Flyway migrations use PostgreSQL-only syntax that H2
 * rejects.  See CLAUDE.md "Slice test for every custom @Query".
 *
 * <p>Issue #736 — Tournament v2 B.1.
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class StandingsEntryRepositoryTest {

    @Autowired private TestEntityManager em;
    @Autowired private StandingsEntryRepository repository;

    // ─── seed helpers ────────────────────────────────────────────────────────

    private TournamentEvent persistEvent(String name) {
        return em.persist(TournamentEvent.builder()
                .name(name)
                .startDate(LocalDate.now().plusDays(7))
                .endDate(LocalDate.now().plusDays(8))
                .build());
    }

    private Team persistTeam(String name) {
        return em.persist(Team.builder().name(name).build());
    }

    private EventDivision persistDivision(TournamentEvent event, String name) {
        return em.persist(EventDivision.builder()
                .event(event)
                .name(name)
                .build());
    }

    private StandingsEntry persistEntry(TournamentEvent event, Team team, EventDivision division) {
        return em.persist(StandingsEntry.builder()
                .event(event)
                .team(team)
                .division(division)
                .build());
    }

    // ─── findByEventIdAndDivisionId ───────────────────────────────────────────

    @Test
    void findByEventIdAndDivisionId_returnsOnlyMatchingRows() {
        TournamentEvent event = persistEvent("Spring Cup");
        Team            t1    = persistTeam("Alpha");
        Team            t2    = persistTeam("Bravo");
        Team            t3    = persistTeam("Charlie");
        EventDivision   divA  = persistDivision(event, "Open");
        EventDivision   divB  = persistDivision(event, "U18");

        StandingsEntry e1 = persistEntry(event, t1, divA);
        StandingsEntry e2 = persistEntry(event, t2, divA);
        persistEntry(event, t3, divB); // different division — must not appear

        em.flush();
        em.clear();

        List<StandingsEntry> results = repository.findByEventIdAndDivisionId(event.getId(), divA.getId());

        assertThat(results)
                .extracting(StandingsEntry::getId)
                .containsExactlyInAnyOrder(e1.getId(), e2.getId());
    }

    // ─── findByEventIdAndTeamIdAndDivisionId — null division ─────────────────

    @Test
    void findByEventIdAndTeamIdAndDivisionId_nullDivision_returnsNullDivisionRow() {
        TournamentEvent event = persistEvent("Fall Classic");
        Team            team  = persistTeam("Rockets");
        EventDivision   div   = persistDivision(event, "Open");

        StandingsEntry nullDivRow = persistEntry(event, team, null);   // division = NULL
        persistEntry(event, team, div);                                  // division = divA — must NOT be returned

        em.flush();
        em.clear();

        Optional<StandingsEntry> found =
                repository.findByEventIdAndTeamIdAndDivisionId(event.getId(), team.getId(), null);

        assertThat(found).isPresent();
        assertThat(found.get().getId()).isEqualTo(nullDivRow.getId());
        assertThat(found.get().getDivision()).isNull();
    }

    @Test
    void findByEventIdAndTeamIdAndDivisionId_specificDivision_doesNotReturnNullDivisionRow() {
        TournamentEvent event = persistEvent("Winter Bowl");
        Team            team  = persistTeam("Storm");
        EventDivision   div   = persistDivision(event, "Elite");

        persistEntry(event, team, null);              // null division row — must NOT appear
        StandingsEntry divRow = persistEntry(event, team, div);

        em.flush();
        em.clear();

        Optional<StandingsEntry> found =
                repository.findByEventIdAndTeamIdAndDivisionId(event.getId(), team.getId(), div.getId());

        assertThat(found).isPresent();
        assertThat(found.get().getId()).isEqualTo(divRow.getId());
    }
}
