package com.dtached.auth.infrastructure.repository;

import com.dtached.auth.domain.entity.User;
import com.dtached.auth.domain.enums.AuthProvider;
import com.dtached.shared.domain.enums.UserRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);
    boolean existsByEmail(String email);
    Optional<User> findByConfirmationToken(String confirmationToken);
    Optional<User> findByPasswordResetToken(String passwordResetToken);
    Optional<User> findByAuthProviderAndProviderId(AuthProvider authProvider, String providerId);
    List<User> findByRole(UserRole role);

    @Query(value = "SELECT * FROM users u WHERE " +
           "u.role != 'ADMIN' AND " +
           "(CAST(:role AS VARCHAR) IS NULL OR u.role = CAST(:role AS VARCHAR)) AND " +
           "(CAST(:search AS VARCHAR) IS NULL OR LOWER(u.first_name) LIKE LOWER(CONCAT('%', CAST(:search AS VARCHAR), '%')) " +
           "OR LOWER(u.last_name) LIKE LOWER(CONCAT('%', CAST(:search AS VARCHAR), '%')) " +
           "OR LOWER(u.email) LIKE LOWER(CONCAT('%', CAST(:search AS VARCHAR), '%'))) " +
           "ORDER BY u.created_at DESC",
           nativeQuery = true)
    List<User> searchUsers(@Param("role") String role, @Param("search") String search);

    List<User> findTop10ByOrderByCreatedAtDesc();

    /**
     * Atomically increment the per-user TOTP failure counter (#357).
     *
     * <p>DB-level update avoids a read-modify-write race: two concurrent failed
     * TOTP attempts on the same user row would both read N and both write N+1,
     * causing a lost update. The increment is authoritative; callers should bump
     * the in-memory value by +1 to reflect the new state for the current request.
     *
     * @return number of rows updated (always 1 when the user exists)
     */
    @Modifying(clearAutomatically = true)
    @Query("UPDATE User u SET u.totpFailureCount = u.totpFailureCount + 1 WHERE u.id = :id")
    int incrementTotpFailureCount(@Param("id") Long id);

    /**
     * Atomically reset the per-user TOTP failure counter to zero (#357).
     *
     * <p>The conditional {@code AND u.totpFailureCount > 0} avoids an unnecessary
     * dirty write when the counter is already zero (common case for first-time 2FA
     * users). Returns 0 when there was nothing to reset.
     *
     * @return number of rows updated (1 if counter was non-zero, 0 otherwise)
     */
    @Modifying(clearAutomatically = true)
    @Query("UPDATE User u SET u.totpFailureCount = 0 WHERE u.id = :id AND u.totpFailureCount > 0")
    int resetTotpFailureCount(@Param("id") Long id);

    /**
     * Bump {@code last_active_at} for the authenticated user (#648).
     *
     * <p>Called from {@link com.dtached.auth.infrastructure.jwt.LastActiveAtFilter}
     * on every authenticated request, throttled to at most once per 30s per email
     * so we are not writing on every poll. The filter swallows failures so a DB
     * hiccup here never fails the caller's request.
     *
     * @return number of rows updated (1 when the user exists, 0 otherwise)
     */
    @Modifying(clearAutomatically = true)
    @Query("UPDATE User u SET u.lastActiveAt = :now WHERE u.email = :email")
    int touchLastActiveAt(@Param("email") String email, @Param("now") LocalDateTime now);
}
