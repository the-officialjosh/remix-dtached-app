package com.dtached.auth.infrastructure.repository;

import com.dtached.auth.domain.entity.RefreshToken;
import com.dtached.auth.domain.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    /**
     * Locate a token by its opaque string, including rows where
     * {@code revoked=true}. The family-replay detector (#357) relies on
     * revoked rows being findable so a repeated presentation of a rotated
     * token can be distinguished from a lookup miss.
     */
    Optional<RefreshToken> findByToken(String token);

    @Modifying
    @Query("DELETE FROM RefreshToken rt WHERE rt.user = :user")
    void deleteByUser(User user);

    @Modifying
    @Query("UPDATE RefreshToken rt SET rt.revoked = true WHERE rt.user = :user")
    void revokeAllByUser(User user);

    @Modifying
    @Query("UPDATE RefreshToken rt SET rt.revoked = true WHERE rt.token = :token")
    void revokeByToken(String token);

    /**
     * Revoke every still-active token in the given rotation chain (#357).
     *
     * <p>Called when the facade detects a revoked-token replay: the attacker
     * has presented an already-rotated token, so whichever live descendant
     * is currently in a legitimate client's hands must be killed too.
     *
     * @return the number of rows flipped from revoked=false to revoked=true
     */
    @Modifying(clearAutomatically = true)
    @Query("UPDATE RefreshToken rt SET rt.revoked = true "
            + "WHERE rt.familyId = :familyId AND rt.revoked = false")
    int revokeFamily(@Param("familyId") UUID familyId);
}
