package com.dtached.repository;

import com.dtached.model.Team;
import com.dtached.model.TeamDivision;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link DataJpaTest} for {@link TeamDivisionRepository}.
 *
 * <p>Validates that the {@code @Modifying} increment methods
 * ({@link TeamDivisionRepository#incrementPlayerCodeUseCount} and
 * {@link TeamDivisionRepository#incrementCoachCodeUseCount}) enforce the
 * max-uses guard clause: they only increment when the use count is still
 * below the maximum, and return the affected row count (1 on success, 0 when
 * already at max).
 */
@DataJpaTest
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class TeamDivisionRepositoryTest {

    @Autowired private TestEntityManager em;
    @Autowired private TeamDivisionRepository repository;

    @Test
    void incrementPlayerCodeUseCount_incrementsWhenBelowMax() {
        // Arrange
        Team team = em.persist(Team.builder()
                .name("Bandits")
                .build());
        TeamDivision division = em.persist(TeamDivision.builder()
                .team(team)
                .name("A-Division")
                .playerCodeUseCount(0)
                .playerCodeMaxUses(50)
                .build());

        em.flush();
        em.clear();

        // Act
        int result = repository.incrementPlayerCodeUseCount(division.getId());

        em.flush();
        em.clear();

        // Assert
        assertThat(result).as("increment should affect 1 row").isEqualTo(1);

        TeamDivision updated = em.find(TeamDivision.class, division.getId());
        assertThat(updated.getPlayerCodeUseCount())
                .as("playerCodeUseCount should be incremented to 1")
                .isEqualTo(1);
    }

    @Test
    void incrementPlayerCodeUseCount_returnsZeroWhenAtMax() {
        // Arrange
        Team team = em.persist(Team.builder()
                .name("Bandits")
                .build());
        TeamDivision division = em.persist(TeamDivision.builder()
                .team(team)
                .name("A-Division")
                .playerCodeUseCount(50)
                .playerCodeMaxUses(50)
                .build());

        em.flush();
        em.clear();

        // Act
        int result = repository.incrementPlayerCodeUseCount(division.getId());

        em.flush();
        em.clear();

        // Assert
        assertThat(result).as("increment should affect 0 rows when at max").isEqualTo(0);

        TeamDivision unchanged = em.find(TeamDivision.class, division.getId());
        assertThat(unchanged.getPlayerCodeUseCount())
                .as("playerCodeUseCount should remain at max")
                .isEqualTo(50);
    }

    @Test
    void incrementCoachCodeUseCount_incrementsWhenBelowMax() {
        // Arrange
        Team team = em.persist(Team.builder()
                .name("Bandits")
                .build());
        TeamDivision division = em.persist(TeamDivision.builder()
                .team(team)
                .name("A-Division")
                .coachCodeUseCount(0)
                .coachCodeMaxUses(10)
                .build());

        em.flush();
        em.clear();

        // Act
        int result = repository.incrementCoachCodeUseCount(division.getId());

        em.flush();
        em.clear();

        // Assert
        assertThat(result).as("increment should affect 1 row").isEqualTo(1);

        TeamDivision updated = em.find(TeamDivision.class, division.getId());
        assertThat(updated.getCoachCodeUseCount())
                .as("coachCodeUseCount should be incremented to 1")
                .isEqualTo(1);
    }

    @Test
    void incrementCoachCodeUseCount_returnsZeroWhenAtMax() {
        // Arrange
        Team team = em.persist(Team.builder()
                .name("Bandits")
                .build());
        TeamDivision division = em.persist(TeamDivision.builder()
                .team(team)
                .name("A-Division")
                .coachCodeUseCount(10)
                .coachCodeMaxUses(10)
                .build());

        em.flush();
        em.clear();

        // Act
        int result = repository.incrementCoachCodeUseCount(division.getId());

        em.flush();
        em.clear();

        // Assert
        assertThat(result).as("increment should affect 0 rows when at max").isEqualTo(0);

        TeamDivision unchanged = em.find(TeamDivision.class, division.getId());
        assertThat(unchanged.getCoachCodeUseCount())
                .as("coachCodeUseCount should remain at max")
                .isEqualTo(10);
    }
}
