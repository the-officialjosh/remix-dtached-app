package com.dtached.auth.infrastructure.repository;

import com.dtached.auth.domain.entity.RefreshToken;
import com.dtached.auth.domain.entity.User;
import com.dtached.auth.domain.enums.AuthProvider;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import com.dtached.auth.infrastructure.repository.RefreshTokenRepository;

/**
 * {@link DataJpaTest} for {@link RefreshTokenRepository}.
 *
 * <p>Validates that {@code @Modifying} queries correctly scope mutations to
 * the target user/token. Tests cover {@code deleteByUser}, {@code revokeAllByUser},
 * and {@code revokeByToken} to ensure they do not affect tokens outside their
 * scope (tracks issue #394).
 *
 * <p>Flyway is disabled via {@code @TestPropertySource} so Hibernate can build
 * the schema from entities against H2 — production Flyway migrations use
 * PostgreSQL-only syntax that H2 rejects.
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class RefreshTokenRepositoryTest {

    @Autowired private TestEntityManager em;
    @Autowired private RefreshTokenRepository repository;

    @Test
    void deleteByUser_removesAllTokensForUser() {
        User user1 = em.persist(User.builder()
                .email("user1@test.com")
                .authProvider(AuthProvider.LOCAL)
                .build());
        User user2 = em.persist(User.builder()
                .email("user2@test.com")
                .authProvider(AuthProvider.LOCAL)
                .build());

        RefreshToken token1 = em.persist(RefreshToken.builder()
                .token(UUID.randomUUID().toString())
                .user(user1)
                .expiresAt(LocalDateTime.now().plusDays(7))
                .build());
        RefreshToken token2 = em.persist(RefreshToken.builder()
                .token(UUID.randomUUID().toString())
                .user(user1)
                .expiresAt(LocalDateTime.now().plusDays(7))
                .build());
        RefreshToken token3 = em.persist(RefreshToken.builder()
                .token(UUID.randomUUID().toString())
                .user(user2)
                .expiresAt(LocalDateTime.now().plusDays(7))
                .build());

        em.flush();
        em.clear();

        repository.deleteByUser(user1);
        em.flush();
        em.clear();

        assertThat(repository.findByToken(token1.getToken())).isEmpty();
        assertThat(repository.findByToken(token2.getToken())).isEmpty();
        assertThat(repository.findByToken(token3.getToken())).isPresent();
    }

    @Test
    void revokeAllByUser_setsRevokedTrueForAllUserTokens() {
        User user = em.persist(User.builder()
                .email("user@test.com")
                .authProvider(AuthProvider.LOCAL)
                .build());

        RefreshToken token1 = em.persist(RefreshToken.builder()
                .token(UUID.randomUUID().toString())
                .user(user)
                .expiresAt(LocalDateTime.now().plusDays(7))
                .revoked(false)
                .build());
        RefreshToken token2 = em.persist(RefreshToken.builder()
                .token(UUID.randomUUID().toString())
                .user(user)
                .expiresAt(LocalDateTime.now().plusDays(7))
                .revoked(false)
                .build());

        em.flush();
        em.clear();

        repository.revokeAllByUser(user);
        em.flush();
        em.clear();

        RefreshToken found1 = repository.findByToken(token1.getToken()).orElseThrow();
        RefreshToken found2 = repository.findByToken(token2.getToken()).orElseThrow();

        assertThat(found1.getRevoked()).isTrue();
        assertThat(found2.getRevoked()).isTrue();
    }

    @Test
    void revokeByToken_setsRevokedForSpecificToken() {
        User user = em.persist(User.builder()
                .email("user@test.com")
                .authProvider(AuthProvider.LOCAL)
                .build());

        RefreshToken token1 = em.persist(RefreshToken.builder()
                .token(UUID.randomUUID().toString())
                .user(user)
                .expiresAt(LocalDateTime.now().plusDays(7))
                .revoked(false)
                .build());
        RefreshToken token2 = em.persist(RefreshToken.builder()
                .token(UUID.randomUUID().toString())
                .user(user)
                .expiresAt(LocalDateTime.now().plusDays(7))
                .revoked(false)
                .build());

        em.flush();
        em.clear();

        repository.revokeByToken(token1.getToken());
        em.flush();
        em.clear();

        RefreshToken found1 = repository.findByToken(token1.getToken()).orElseThrow();
        RefreshToken found2 = repository.findByToken(token2.getToken()).orElseThrow();

        assertThat(found1.getRevoked()).isTrue();
        assertThat(found2.getRevoked()).isFalse();
    }

    /**
     * #357 — revokeFamily flips revoked=true on every live token sharing
     * the given familyId and leaves tokens in other families alone.
     */
    @Test
    void revokeFamily_revokesOnlyMembersOfThatFamily() {
        User user = em.persist(User.builder()
                .email("user@test.com")
                .authProvider(AuthProvider.LOCAL)
                .build());

        UUID familyA = UUID.randomUUID();
        UUID familyB = UUID.randomUUID();

        RefreshToken a1 = em.persist(RefreshToken.builder()
                .token(UUID.randomUUID().toString())
                .user(user)
                .familyId(familyA)
                .expiresAt(LocalDateTime.now().plusDays(7))
                .revoked(false)
                .build());
        RefreshToken a2 = em.persist(RefreshToken.builder()
                .token(UUID.randomUUID().toString())
                .user(user)
                .familyId(familyA)
                .expiresAt(LocalDateTime.now().plusDays(7))
                .revoked(false)
                .build());
        RefreshToken b1 = em.persist(RefreshToken.builder()
                .token(UUID.randomUUID().toString())
                .user(user)
                .familyId(familyB)
                .expiresAt(LocalDateTime.now().plusDays(7))
                .revoked(false)
                .build());

        em.flush();
        em.clear();

        int rows = repository.revokeFamily(familyA);
        em.flush();
        em.clear();

        assertThat(rows).isEqualTo(2);
        assertThat(repository.findByToken(a1.getToken()).orElseThrow().getRevoked()).isTrue();
        assertThat(repository.findByToken(a2.getToken()).orElseThrow().getRevoked()).isTrue();
        assertThat(repository.findByToken(b1.getToken()).orElseThrow().getRevoked()).isFalse();
    }

    /**
     * #357 — revokeFamily only touches live rows; already-revoked tokens are
     * left untouched and NOT counted in the return value. Important because
     * the replay detector's row count is used in audit metadata.
     */
    @Test
    void revokeFamily_skipsAlreadyRevokedRows() {
        User user = em.persist(User.builder()
                .email("user@test.com")
                .authProvider(AuthProvider.LOCAL)
                .build());

        UUID family = UUID.randomUUID();

        em.persist(RefreshToken.builder()
                .token(UUID.randomUUID().toString())
                .user(user)
                .familyId(family)
                .expiresAt(LocalDateTime.now().plusDays(7))
                .revoked(true) // already revoked (the token that was replayed)
                .build());
        em.persist(RefreshToken.builder()
                .token(UUID.randomUUID().toString())
                .user(user)
                .familyId(family)
                .expiresAt(LocalDateTime.now().plusDays(7))
                .revoked(false) // live sibling
                .build());

        em.flush();
        em.clear();

        int rows = repository.revokeFamily(family);
        assertThat(rows).isEqualTo(1);
    }

    @Test
    void deleteByUser_doesNotAffectOtherUsers() {
        User user1 = em.persist(User.builder()
                .email("user1@test.com")
                .authProvider(AuthProvider.LOCAL)
                .build());
        User user2 = em.persist(User.builder()
                .email("user2@test.com")
                .authProvider(AuthProvider.LOCAL)
                .build());

        RefreshToken token1 = em.persist(RefreshToken.builder()
                .token(UUID.randomUUID().toString())
                .user(user1)
                .expiresAt(LocalDateTime.now().plusDays(7))
                .build());
        RefreshToken token2 = em.persist(RefreshToken.builder()
                .token(UUID.randomUUID().toString())
                .user(user2)
                .expiresAt(LocalDateTime.now().plusDays(7))
                .build());

        em.flush();
        em.clear();

        repository.deleteByUser(user1);
        em.flush();
        em.clear();

        assertThat(repository.findByToken(token1.getToken())).isEmpty();
        assertThat(repository.findByToken(token2.getToken())).isPresent();
    }
}
