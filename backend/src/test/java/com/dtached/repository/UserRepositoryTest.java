package com.dtached.repository;

import com.dtached.model.User;
import com.dtached.model.enums.AuthProvider;
import com.dtached.model.enums.UserRole;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link DataJpaTest} for {@link UserRepository}.
 *
 * <p>Validates the native SQL query {@link UserRepository#searchUsers} correctly
 * filters users by role and search term, while excluding ADMIN users.
 *
 * <p>The {@code searchUsers} method is a native query that uses PostgreSQL-specific
 * SQL (CAST, CONCAT, LIKE). H2 is configured with PostgreSQL compatibility mode
 * to handle this syntax during tests.
 *
 * <p>Flyway is disabled so Hibernate can build the schema from entities against H2.
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.datasource.url=jdbc:h2:mem:testdb;MODE=PostgreSQL"
})
class UserRepositoryTest {

    @Autowired private TestEntityManager em;
    @Autowired private UserRepository repository;

    @Test
    void searchUsers_filtersByRole() {
        // Create PLAYER user
        User playerUser = em.persist(User.builder()
                .email("player@test.com")
                .firstName("John")
                .lastName("Player")
                .role(UserRole.PLAYER)
                .authProvider(AuthProvider.LOCAL)
                .createdAt(LocalDateTime.now())
                .build());

        // Create COACH user
        User coachUser = em.persist(User.builder()
                .email("coach@test.com")
                .firstName("Jane")
                .lastName("Coach")
                .role(UserRole.COACH)
                .authProvider(AuthProvider.LOCAL)
                .createdAt(LocalDateTime.now())
                .build());

        em.flush();
        em.clear();

        // Search for only PLAYER users with no search term
        List<User> results = repository.searchUsers("PLAYER", null);

        assertThat(results)
                .as("should return only PLAYER user")
                .hasSize(1)
                .extracting(User::getEmail)
                .contains("player@test.com");
        assertThat(results.get(0).getRole()).isEqualTo(UserRole.PLAYER);
    }

    @Test
    void searchUsers_filtersBySearchTerm() {
        // Create users with different names
        User john = em.persist(User.builder()
                .email("john@test.com")
                .firstName("John")
                .lastName("Doe")
                .role(UserRole.PLAYER)
                .authProvider(AuthProvider.LOCAL)
                .createdAt(LocalDateTime.now().minusHours(2))
                .build());

        User jane = em.persist(User.builder()
                .email("jane@test.com")
                .firstName("Jane")
                .lastName("Smith")
                .role(UserRole.COACH)
                .authProvider(AuthProvider.LOCAL)
                .createdAt(LocalDateTime.now().minusHours(1))
                .build());

        em.persist(User.builder()
                .email("bob@test.com")
                .firstName("Bob")
                .lastName("Johnson")
                .role(UserRole.PLAYER)
                .authProvider(AuthProvider.LOCAL)
                .createdAt(LocalDateTime.now())
                .build());

        em.flush();
        em.clear();

        // Search for "john" without role filter
        List<User> results = repository.searchUsers(null, "john");

        assertThat(results)
                .as("should return users matching 'john'")
                .hasSize(2)
                .extracting(User::getEmail)
                .containsExactlyInAnyOrder("john@test.com", "bob@test.com");
    }

    @Test
    void searchUsers_excludesAdmins() {
        // Create ADMIN user
        User adminUser = em.persist(User.builder()
                .email("admin@test.com")
                .firstName("Admin")
                .lastName("User")
                .role(UserRole.ADMIN)
                .authProvider(AuthProvider.LOCAL)
                .createdAt(LocalDateTime.now())
                .build());

        // Create non-ADMIN user
        User playerUser = em.persist(User.builder()
                .email("player@test.com")
                .firstName("Player")
                .lastName("User")
                .role(UserRole.PLAYER)
                .authProvider(AuthProvider.LOCAL)
                .createdAt(LocalDateTime.now())
                .build());

        em.flush();
        em.clear();

        // Search with no filters — should exclude ADMIN
        List<User> results = repository.searchUsers(null, null);

        assertThat(results)
                .as("should not include ADMIN users")
                .extracting(User::getEmail)
                .doesNotContain("admin@test.com")
                .contains("player@test.com");
    }

    @Test
    void searchUsers_returnsAllNonAdminWhenNoFilters() {
        // Create PLAYER and COACH users (non-ADMIN)
        User playerUser = em.persist(User.builder()
                .email("player@test.com")
                .firstName("John")
                .lastName("Player")
                .role(UserRole.PLAYER)
                .authProvider(AuthProvider.LOCAL)
                .createdAt(LocalDateTime.now().minusHours(1))
                .build());

        User coachUser = em.persist(User.builder()
                .email("coach@test.com")
                .firstName("Jane")
                .lastName("Coach")
                .role(UserRole.COACH)
                .authProvider(AuthProvider.LOCAL)
                .createdAt(LocalDateTime.now())
                .build());

        em.flush();
        em.clear();

        // Search with no filters
        List<User> results = repository.searchUsers(null, null);

        assertThat(results)
                .as("should return all non-ADMIN users")
                .hasSize(2)
                .extracting(User::getEmail)
                .containsExactlyInAnyOrder("player@test.com", "coach@test.com");
    }

    @Test
    void searchUsers_combinedRoleAndSearchTerm() {
        // Create users with role COACH
        User jane = em.persist(User.builder()
                .email("jane@test.com")
                .firstName("Jane")
                .lastName("Smith")
                .role(UserRole.COACH)
                .authProvider(AuthProvider.LOCAL)
                .createdAt(LocalDateTime.now().minusHours(2))
                .build());

        User john = em.persist(User.builder()
                .email("john@test.com")
                .firstName("John")
                .lastName("Coach")
                .role(UserRole.COACH)
                .authProvider(AuthProvider.LOCAL)
                .createdAt(LocalDateTime.now().minusHours(1))
                .build());

        // Create PLAYER user that should be filtered out by role
        User player = em.persist(User.builder()
                .email("player-john@test.com")
                .firstName("John")
                .lastName("Player")
                .role(UserRole.PLAYER)
                .authProvider(AuthProvider.LOCAL)
                .createdAt(LocalDateTime.now())
                .build());

        em.flush();
        em.clear();

        // Search for COACH role and "john" search term
        List<User> results = repository.searchUsers("COACH", "john");

        assertThat(results)
                .as("should return only COACH users matching 'john'")
                .hasSize(1)
                .extracting(User::getEmail)
                .contains("john@test.com");
    }

    @Test
    void searchUsers_returnsEmptyWhenNoMatch() {
        em.persist(User.builder()
                .email("alice@test.com")
                .firstName("Alice")
                .lastName("Brown")
                .role(UserRole.PLAYER)
                .authProvider(AuthProvider.LOCAL)
                .createdAt(LocalDateTime.now())
                .build());

        em.flush();
        em.clear();

        // Search for nonexistent term
        List<User> results = repository.searchUsers(null, "nonexistent");

        assertThat(results)
                .as("should return empty list when no match")
                .isEmpty();
    }

    @Test
    void searchUsers_ordersByCreatedAtDesc() {
        // Create users in chronological order
        User oldest = em.persist(User.builder()
                .email("oldest@test.com")
                .firstName("Oldest")
                .lastName("User")
                .role(UserRole.PLAYER)
                .authProvider(AuthProvider.LOCAL)
                .createdAt(LocalDateTime.now().minusHours(3))
                .build());

        User middle = em.persist(User.builder()
                .email("middle@test.com")
                .firstName("Middle")
                .lastName("User")
                .role(UserRole.PLAYER)
                .authProvider(AuthProvider.LOCAL)
                .createdAt(LocalDateTime.now().minusHours(1))
                .build());

        User newest = em.persist(User.builder()
                .email("newest@test.com")
                .firstName("Newest")
                .lastName("User")
                .role(UserRole.PLAYER)
                .authProvider(AuthProvider.LOCAL)
                .createdAt(LocalDateTime.now())
                .build());

        em.flush();
        em.clear();

        // Search with no filters
        List<User> results = repository.searchUsers(null, null);

        assertThat(results)
                .as("should be ordered by created_at DESC")
                .extracting(User::getEmail)
                .containsExactly("newest@test.com", "middle@test.com", "oldest@test.com");
    }
}
