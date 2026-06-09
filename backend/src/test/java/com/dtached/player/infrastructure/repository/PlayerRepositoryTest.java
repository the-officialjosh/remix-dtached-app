package com.dtached.player.infrastructure.repository;

import com.dtached.player.domain.entity.Player;
import com.dtached.team.domain.entity.Team;
import com.dtached.auth.domain.entity.User;
import com.dtached.auth.domain.enums.AuthProvider;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.TestPropertySource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Canonical {@link DataJpaTest} example (tracks issue #396).
 *
 * <p>Validates that {@link PlayerRepository#findPlayersWithIncompleteProfiles}
 * returns players with incomplete profile data (missing height, weight, bio, or
 * photoUrl) and correctly eager-fetches the user association via {@code JOIN FETCH}.
 *
 * <p>Assertions use {@link Hibernate#isInitialized} because {@code @DataJpaTest}
 * wraps each method in an open transaction; simply reading a lazy association
 * would transparently resolve it via an extra SELECT, masking a dropped
 * {@code JOIN FETCH} clause.
 *
 * <p>Flyway is disabled via {@code @TestPropertySource} so Hibernate can build
 * the schema from entities against H2 — the production Flyway migrations use
 * PostgreSQL-only syntax that H2 rejects.
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class PlayerRepositoryTest {

    @Autowired private TestEntityManager em;
    @Autowired private PlayerRepository repository;

    @Test
    void findPlayersWithIncompleteProfiles_returnsPlayersMissingFields() {
        // Arrange: Create a user and a player with missing profile fields (height = null)
        User user = em.persist(User.builder()
                .email("player@example.com")
                .authProvider(AuthProvider.LOCAL)
                .build());
        Player player = em.persist(Player.builder()
                .user(user)
                .firstName("John")
                .lastName("Doe")
                .height(null)  // Missing height
                .weight("185")
                .bio("Defensive specialist")
                .photoUrl("https://example.com/photo.jpg")
                .build());

        em.flush();
        em.clear();

        // Act
        List<Player> found = repository.findPlayersWithIncompleteProfiles();

        // Assert
        assertThat(found)
                .as("should find player with incomplete profile")
                .hasSize(1)
                .contains(player);

        assertThat(Hibernate.isInitialized(found.get(0).getUser()))
                .as("user must be eager-fetched by JOIN FETCH")
                .isTrue();
        assertThat(found.get(0).getUser().getEmail())
                .isEqualTo("player@example.com");
    }

    @Test
    void findPlayersWithIncompleteProfiles_excludesCompleteProfiles() {
        // Arrange: Create a user and a player with all profile fields filled
        User user = em.persist(User.builder()
                .email("complete@example.com")
                .authProvider(AuthProvider.LOCAL)
                .build());
        Player player = em.persist(Player.builder()
                .user(user)
                .firstName("Jane")
                .lastName("Smith")
                .height("5'8\"")
                .weight("160")
                .bio("Offensive threat")
                .photoUrl("https://example.com/photo.jpg")
                .build());

        em.flush();
        em.clear();

        // Act
        List<Player> found = repository.findPlayersWithIncompleteProfiles();

        // Assert
        assertThat(found)
                .as("should not return players with complete profiles")
                .isEmpty();
    }

    @Test
    void countOnboardedPlayers_excludesOrphansAndMissingDob() {
        // Onboarded — user + dob -> counted
        User userA = em.persist(User.builder().email("a@example.com").authProvider(AuthProvider.LOCAL).build());
        em.persist(Player.builder()
                .user(userA).firstName("A").lastName("One").dob("2000-01-01").build());

        // Onboarded — second valid row -> counted
        User userB = em.persist(User.builder().email("b@example.com").authProvider(AuthProvider.LOCAL).build());
        em.persist(Player.builder()
                .user(userB).firstName("B").lastName("Two").dob("2001-02-02").build());

        // Orphan — no user -> excluded
        em.persist(Player.builder()
                .user(null).firstName("Orphan").lastName("Row").dob("1999-03-03").build());

        // Has user but no DOB -> excluded (incomplete onboarding)
        User userC = em.persist(User.builder().email("c@example.com").authProvider(AuthProvider.LOCAL).build());
        em.persist(Player.builder()
                .user(userC).firstName("C").lastName("NoDob").dob(null).build());

        em.flush();
        em.clear();

        assertThat(repository.countOnboardedPlayers())
                .as("only fully onboarded players (user + dob) should be counted")
                .isEqualTo(2L);
    }

    @Test
    void findPlayersWithIncompleteProfiles_excludesPlayersWithoutUser() {
        // Arrange: Create a player with no user association
        Player player = em.persist(Player.builder()
                .user(null)  // No user
                .firstName("Unlinked")
                .lastName("Player")
                .height(null)
                .weight(null)
                .bio(null)
                .photoUrl(null)
                .build());

        em.flush();
        em.clear();

        // Act
        List<Player> found = repository.findPlayersWithIncompleteProfiles();

        // Assert
        assertThat(found)
                .as("should not return players without a user association")
                .isEmpty();
    }

    @Test
    void findByUserIdWithTeam_eagerFetchesTeam() {
        User user = em.persist(User.builder()
                .email("multi@example.com").authProvider(AuthProvider.LOCAL).build());
        Team team = em.persist(Team.builder().name("Bandits").build());
        em.persist(Player.builder().user(user).team(team).firstName("Jo").lastName("Doe").build());

        em.flush();
        em.clear();

        List<Player> found = repository.findByUserIdWithTeam(user.getId());

        assertThat(found).hasSize(1);
        assertThat(Hibernate.isInitialized(found.get(0).getTeam()))
                .as("team must be eager-fetched by LEFT JOIN FETCH").isTrue();
        assertThat(found.get(0).getTeam().getName()).isEqualTo("Bandits");
    }

    @Test
    void findByUserIdWithTeam_includesTeamlessRows() {
        User user = em.persist(User.builder()
                .email("free@example.com").authProvider(AuthProvider.LOCAL).build());
        em.persist(Player.builder().user(user).firstName("Free").lastName("Agent").build());

        em.flush();
        em.clear();

        List<Player> found = repository.findByUserIdWithTeam(user.getId());

        assertThat(found).as("LEFT JOIN FETCH keeps team-less rows").hasSize(1);
        assertThat(found.get(0).getTeam()).isNull();
    }

    @Test
    void findAllForContactSheet_eagerFetchesUserAndTeam() {
        User user = em.persist(User.builder()
                .email("contact@example.com")
                .authProvider(AuthProvider.LOCAL)
                .build());
        Team team = em.persist(Team.builder().name("Bandits").build());
        em.persist(Player.builder()
                .user(user)
                .team(team)
                .firstName("Jo")
                .lastName("Doe")
                .build());

        em.flush();
        em.clear();

        List<Player> found = repository.findAllForContactSheet();

        assertThat(found).hasSize(1);
        assertThat(Hibernate.isInitialized(found.get(0).getUser()))
                .as("user must be eager-fetched by LEFT JOIN FETCH (email source)").isTrue();
        assertThat(Hibernate.isInitialized(found.get(0).getTeam()))
                .as("team must be eager-fetched by LEFT JOIN FETCH").isTrue();
        assertThat(found.get(0).getUser().getEmail()).isEqualTo("contact@example.com");
        assertThat(found.get(0).getTeam().getName()).isEqualTo("Bandits");
    }

    @Test
    void findAllForContactSheet_includesTeamlessFreeAgents() {
        User user = em.persist(User.builder()
                .email("freeagent@example.com")
                .authProvider(AuthProvider.LOCAL)
                .build());
        em.persist(Player.builder()
                .user(user)
                .firstName("Free")
                .lastName("Agent")
                .build());

        em.flush();
        em.clear();

        List<Player> found = repository.findAllForContactSheet();

        assertThat(found)
                .as("LEFT JOIN FETCH must still return players with no team")
                .hasSize(1);
        assertThat(found.get(0).getTeam()).isNull();
    }
}
