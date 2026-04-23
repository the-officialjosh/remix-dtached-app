package com.dtached.auth.infrastructure.repository;

import com.dtached.auth.domain.entity.User;
import com.dtached.auth.domain.enums.AuthProvider;
import com.dtached.shared.domain.enums.UserRole;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.player.domain.entity.Player;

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

    // ─────────────────────── #357 — atomic TOTP counter queries ───────────────────────

    /**
     * #357 — {@link UserRepository#incrementTotpFailureCount} must atomically
     * increment the column at the DB level so concurrent bad TOTP attempts
     * accumulate correctly without a lost-update race.
     *
     * <p>Assertion uses a re-read after flush+clear so we verify the durable
     * DB row and not the stale first-level cache value.
     */
    @Test
    void incrementTotpFailureCount_incrementsDbRow() {
        User user = em.persist(User.builder()
                .email("totp-inc@test.com")
                .authProvider(AuthProvider.LOCAL)
                .totpFailureCount(2)
                .createdAt(java.time.LocalDateTime.now())
                .build());

        em.flush();
        em.clear();

        int updated = repository.incrementTotpFailureCount(user.getId());

        em.flush();
        em.clear();

        assertThat(updated).isEqualTo(1);
        User reloaded = repository.findById(user.getId()).orElseThrow();
        assertThat(reloaded.getTotpFailureCount())
                .as("counter must be 3 after one atomic increment")
                .isEqualTo(3);
    }

    /**
     * #357 — incrementing from zero should yield 1.
     */
    @Test
    void incrementTotpFailureCount_incrementsFromZero() {
        User user = em.persist(User.builder()
                .email("totp-zero@test.com")
                .authProvider(AuthProvider.LOCAL)
                .totpFailureCount(0)
                .createdAt(java.time.LocalDateTime.now())
                .build());

        em.flush();
        em.clear();

        repository.incrementTotpFailureCount(user.getId());

        em.flush();
        em.clear();

        User reloaded = repository.findById(user.getId()).orElseThrow();
        assertThat(reloaded.getTotpFailureCount())
                .as("counter must be 1 after incrementing from zero")
                .isEqualTo(1);
    }

    /**
     * #357 — {@link UserRepository#resetTotpFailureCount} must zero the column
     * and return 1 when the counter was non-zero.
     */
    @Test
    void resetTotpFailureCount_zeroesDbRow() {
        User user = em.persist(User.builder()
                .email("totp-reset@test.com")
                .authProvider(AuthProvider.LOCAL)
                .totpFailureCount(4)
                .createdAt(java.time.LocalDateTime.now())
                .build());

        em.flush();
        em.clear();

        int updated = repository.resetTotpFailureCount(user.getId());

        em.flush();
        em.clear();

        assertThat(updated).isEqualTo(1);
        User reloaded = repository.findById(user.getId()).orElseThrow();
        assertThat(reloaded.getTotpFailureCount())
                .as("counter must be 0 after atomic reset")
                .isEqualTo(0);
    }

    /**
     * #357 — reset is a no-op (returns 0) when the counter is already zero,
     * avoiding an unnecessary dirty write for the common first-time 2FA case.
     */
    @Test
    void resetTotpFailureCount_noopWhenAlreadyZero() {
        User user = em.persist(User.builder()
                .email("totp-noop@test.com")
                .authProvider(AuthProvider.LOCAL)
                .totpFailureCount(0)
                .createdAt(java.time.LocalDateTime.now())
                .build());

        em.flush();
        em.clear();

        int updated = repository.resetTotpFailureCount(user.getId());

        assertThat(updated)
                .as("resetTotpFailureCount must return 0 rows when counter is already 0")
                .isEqualTo(0);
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

    // ─────────────────────── #648 — touchLastActiveAt ───────────────────────

    /**
     * #648 — {@link UserRepository#touchLastActiveAt} must scope its
     * {@code UPDATE} to the row matching the given email and overwrite
     * {@code last_active_at} with the supplied timestamp.
     *
     * <p>The filter that drives this (<code>LastActiveAtFilter</code>)
     * swallows exceptions so silent mis-scoped updates or no-ops would
     * never surface at the call site — this slice test is the guard rail.
     */
    @Test
    void touchLastActiveAt_updatesRowForMatchingEmail() {
        LocalDateTime initial = LocalDateTime.now().minusHours(1).withNano(0);
        User user = em.persist(User.builder()
                .email("active-touch@test.com")
                .authProvider(AuthProvider.LOCAL)
                .createdAt(LocalDateTime.now())
                .lastActiveAt(initial)
                .build());

        em.flush();
        em.clear();

        LocalDateTime now = LocalDateTime.now().withNano(0);
        int updated = repository.touchLastActiveAt(user.getEmail(), now);

        em.flush();
        em.clear();

        assertThat(updated)
                .as("touchLastActiveAt must report exactly one row updated for the matching email")
                .isEqualTo(1);

        User reloaded = repository.findById(user.getId()).orElseThrow();
        assertThat(reloaded.getLastActiveAt())
                .as("last_active_at must be overwritten with the supplied timestamp")
                .isEqualTo(now);
    }

    /**
     * #648 — no-op when no user has the given email. The return value is
     * the authoritative signal for the filter.
     */
    @Test
    void touchLastActiveAt_returnsZeroWhenEmailUnknown() {
        em.persist(User.builder()
                .email("real-user@test.com")
                .authProvider(AuthProvider.LOCAL)
                .createdAt(LocalDateTime.now())
                .build());

        em.flush();
        em.clear();

        int updated = repository.touchLastActiveAt(
                "nobody@test.com", LocalDateTime.now());

        assertThat(updated)
                .as("touchLastActiveAt must return 0 when no user matches the email")
                .isZero();
    }

    /**
     * #648 — the email filter must be exact. Updating {@code alice@test.com}
     * must not bump {@code bob@test.com}.
     */
    @Test
    void touchLastActiveAt_doesNotAffectOtherUsers() {
        LocalDateTime baseline = LocalDateTime.now().minusHours(5).withNano(0);
        User alice = em.persist(User.builder()
                .email("alice-scope@test.com")
                .authProvider(AuthProvider.LOCAL)
                .createdAt(LocalDateTime.now())
                .lastActiveAt(baseline)
                .build());
        User bob = em.persist(User.builder()
                .email("bob-scope@test.com")
                .authProvider(AuthProvider.LOCAL)
                .createdAt(LocalDateTime.now())
                .lastActiveAt(baseline)
                .build());

        em.flush();
        em.clear();

        LocalDateTime now = LocalDateTime.now().withNano(0);
        repository.touchLastActiveAt(alice.getEmail(), now);

        em.flush();
        em.clear();

        User reloadedAlice = repository.findById(alice.getId()).orElseThrow();
        User reloadedBob = repository.findById(bob.getId()).orElseThrow();

        assertThat(reloadedAlice.getLastActiveAt())
                .as("Alice's last_active_at must be updated")
                .isEqualTo(now);
        assertThat(reloadedBob.getLastActiveAt())
                .as("Bob's last_active_at must be untouched — the UPDATE must be scoped by email")
                .isEqualTo(baseline);
    }
}
