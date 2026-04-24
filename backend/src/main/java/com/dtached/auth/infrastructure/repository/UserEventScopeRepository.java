package com.dtached.auth.infrastructure.repository;

import com.dtached.auth.domain.entity.UserEventScope;
import com.dtached.shared.domain.enums.UserEventScopeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Repository for {@link UserEventScope}. Revocation is soft (revoked_at
 * non-null); active grants are those where revoked_at IS NULL.
 */
@Repository
public interface UserEventScopeRepository extends JpaRepository<UserEventScope, Long> {

    List<UserEventScope> findByUserIdAndEventIdAndScopeAndRevokedAtIsNull(
            Long userId, Long eventId, UserEventScopeType scope);

    /** All active scopes (any type) granted to {@code userId} on {@code eventId}. */
    List<UserEventScope> findByUserIdAndEventIdAndRevokedAtIsNull(Long userId, Long eventId);

    /** All active scopes granted to {@code userId} across every event. */
    List<UserEventScope> findByUserIdAndRevokedAtIsNull(Long userId);
}
