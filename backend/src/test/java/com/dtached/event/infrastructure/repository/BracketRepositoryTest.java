package com.dtached.event.infrastructure.repository;

import com.dtached.event.domain.entity.Bracket;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.event.domain.enums.BracketType;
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
 * {@link DataJpaTest} slice for {@link BracketRepository}.
 *
 * <p>Flyway is disabled; Hibernate builds the schema from entities against H2.
 * PostgreSQL-specific syntax in V90 would be rejected by H2.
 *
 * <p>Issue #756 — Tournament v2 B.7.
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class BracketRepositoryTest {

    @Autowired private TestEntityManager em;
    @Autowired private BracketRepository repository;

    // ─── seed helpers ────────────────────────────────────────────────────────

    private TournamentEvent persistEvent(String name) {
        return em.persist(TournamentEvent.builder()
                .name(name)
                .startDate(LocalDate.now().plusDays(7))
                .endDate(LocalDate.now().plusDays(8))
                .build());
    }

    private Bracket persistBracket(TournamentEvent event, BracketType type) {
        return em.persist(Bracket.builder()
                .event(event)
                .bracketType(type)
                .build());
    }

    // ─── findByEventId ────────────────────────────────────────────────────────

    @Test
    void findByEventId_returnsAllBracketsForEvent() {
        TournamentEvent event = persistEvent("Spring Cup");
        Bracket single = persistBracket(event, BracketType.SINGLE_ELIM);
        Bracket consolation = persistBracket(event, BracketType.CONSOLATION);

        TournamentEvent otherEvent = persistEvent("Fall Classic");
        persistBracket(otherEvent, BracketType.SINGLE_ELIM); // must not appear

        em.flush();
        em.clear();

        List<Bracket> results = repository.findByEventId(event.getId());

        assertThat(results)
                .extracting(Bracket::getId)
                .containsExactlyInAnyOrder(single.getId(), consolation.getId());
    }

    // ─── findByEventIdAndBracketType ─────────────────────────────────────────

    @Test
    void findByEventIdAndBracketType_returnsMatchingBracket() {
        TournamentEvent event = persistEvent("Winter Bowl");
        Bracket single = persistBracket(event, BracketType.SINGLE_ELIM);
        persistBracket(event, BracketType.DOUBLE_ELIM);

        em.flush();
        em.clear();

        Optional<Bracket> found = repository.findByEventIdAndBracketType(event.getId(), BracketType.SINGLE_ELIM);

        assertThat(found).isPresent();
        assertThat(found.get().getId()).isEqualTo(single.getId());
        assertThat(found.get().getBracketType()).isEqualTo(BracketType.SINGLE_ELIM);
    }

    @Test
    void findByEventIdAndBracketType_returnsEmptyWhenTypeNotPresent() {
        TournamentEvent event = persistEvent("Summer Showdown");
        persistBracket(event, BracketType.SINGLE_ELIM);

        em.flush();
        em.clear();

        Optional<Bracket> found = repository.findByEventIdAndBracketType(event.getId(), BracketType.DOUBLE_ELIM);

        assertThat(found).isEmpty();
    }

    // ─── save + load ─────────────────────────────────────────────────────────

    @Test
    void saveAndLoad_roundTrip() {
        TournamentEvent event = persistEvent("Champions Cup");
        Bracket bracket = persistBracket(event, BracketType.DOUBLE_ELIM);

        em.flush();
        em.clear();

        Bracket loaded = repository.findById(bracket.getId()).orElseThrow();

        assertThat(loaded.getBracketType()).isEqualTo(BracketType.DOUBLE_ELIM);
        assertThat(loaded.getDeletedAt()).isNull();
    }
}
