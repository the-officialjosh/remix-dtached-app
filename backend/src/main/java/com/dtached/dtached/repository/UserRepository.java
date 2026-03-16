package com.dtached.dtached.repository;

import com.dtached.dtached.model.User;
import com.dtached.dtached.model.enums.AuthProvider;
import com.dtached.dtached.model.enums.UserRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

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
}
