package com.dtached.event.infrastructure.repository;

import com.dtached.event.domain.entity.Bracket;
import com.dtached.event.domain.entity.BracketNode;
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
import static org.hibernate.Hibernate.isInitialized;

/**
 * {@link DataJpaTest} slice for {@link BracketNodeRepository}.
 *
 * <p>Flyway is disabled; Hibernate builds the schema from entities against H2.
 * Tests verify ordering, individual lookup, cascade delete, and lazy-collection
 * initialization guards per CLAUDE.md conventions.
 *
 * <p>Issue #756 — Tournament v2 B.7.
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class BracketNodeRepositoryTest {

    @Autowired private TestEntityManager em;
    @Autowired private BracketRepository bracketRepository;
    @Autowired private BracketNodeRepository nodeRepository;

    // ─── seed helpers ────────────────────────────────────────────────────────

    private TournamentEvent persistEvent(String name) {
        return em.persist(TournamentEvent.builder()
                .name(name)
                .startDate(LocalDate.now().plusDays(7))
                .endDate(LocalDate.now().plusDays(8))
                .build());
    }

    private Bracket persistBracket(TournamentEvent event) {
        return em.persist(Bracket.builder()
                .event(event)
                .bracketType(BracketType.SINGLE_ELIM)
                .build());
    }

    private BracketNode persistNode(Bracket bracket, int nodeNumber, int round, int positionInRound) {
        return em.persist(BracketNode.builder()
                .bracket(bracket)
                .nodeNumber(nodeNumber)
                .round(round)
                .positionInRound(positionInRound)
                .build());
    }

    // ─── findByBracketIdOrderByRoundAscPositionInRoundAsc ────────────────────

    @Test
    void findByBracketIdOrdered_returnsNodesInRoundThenPositionOrder() {
        TournamentEvent event = persistEvent("Spring Cup");
        Bracket bracket = persistBracket(event);

        // Persist deliberately out of order to prove sorting
        BracketNode n3 = persistNode(bracket, 3, 2, 1); // round 2, pos 1
        BracketNode n1 = persistNode(bracket, 1, 1, 1); // round 1, pos 1
        BracketNode n2 = persistNode(bracket, 2, 1, 2); // round 1, pos 2

        em.flush();
        em.clear();

        List<BracketNode> ordered =
                nodeRepository.findByBracketIdOrderByRoundAscPositionInRoundAsc(bracket.getId());

        assertThat(ordered).hasSize(3);
        assertThat(ordered.get(0).getId()).isEqualTo(n1.getId());
        assertThat(ordered.get(1).getId()).isEqualTo(n2.getId());
        assertThat(ordered.get(2).getId()).isEqualTo(n3.getId());
    }

    // ─── findByBracketIdAndNodeNumber ─────────────────────────────────────────

    @Test
    void findByBracketIdAndNodeNumber_returnsCorrectNode() {
        TournamentEvent event = persistEvent("Fall Classic");
        Bracket bracket = persistBracket(event);

        BracketNode target = persistNode(bracket, 5, 3, 1);
        persistNode(bracket, 6, 3, 2); // different node_number — must not appear

        em.flush();
        em.clear();

        Optional<BracketNode> found = nodeRepository.findByBracketIdAndNodeNumber(bracket.getId(), 5);

        assertThat(found).isPresent();
        assertThat(found.get().getId()).isEqualTo(target.getId());
        assertThat(found.get().getNodeNumber()).isEqualTo(5);
    }

    @Test
    void findByBracketIdAndNodeNumber_returnsEmptyForMissingNode() {
        TournamentEvent event = persistEvent("Winter Bowl");
        Bracket bracket = persistBracket(event);

        persistNode(bracket, 1, 1, 1);

        em.flush();
        em.clear();

        Optional<BracketNode> found = nodeRepository.findByBracketIdAndNodeNumber(bracket.getId(), 99);

        assertThat(found).isEmpty();
    }

    // ─── cascade delete ───────────────────────────────────────────────────────

    @Test
    void deleteBracket_cascadesDeleteToNodes() {
        TournamentEvent event = persistEvent("Champions Cup");
        Bracket bracket = persistBracket(event);

        persistNode(bracket, 1, 1, 1);
        persistNode(bracket, 2, 1, 2);
        persistNode(bracket, 3, 2, 1);

        em.flush();
        em.clear();

        // Reload and delete bracket — cascade should remove nodes
        bracketRepository.deleteById(bracket.getId());
        em.flush();
        em.clear();

        List<BracketNode> remaining =
                nodeRepository.findByBracketIdOrderByRoundAscPositionInRoundAsc(bracket.getId());

        assertThat(remaining).isEmpty();
    }

    // ─── lazy-collection guard ────────────────────────────────────────────────

    @Test
    void bracket_nodes_collectionIsNotEagerlyInitialized() {
        TournamentEvent event = persistEvent("Lazy Guard Cup");
        Bracket bracket = persistBracket(event);
        persistNode(bracket, 1, 1, 1);

        em.flush();
        em.clear();

        // Load bracket outside the em session to guarantee lazy proxy
        Bracket loaded = bracketRepository.findById(bracket.getId()).orElseThrow();

        // Per CLAUDE.md: assert isInitialized rather than reading the collection,
        // because reading transparently triggers the lazy load inside the open
        // DataJpaTest transaction, masking a missing JOIN FETCH.
        assertThat(isInitialized(loaded.getNodes())).isFalse();
    }
}
