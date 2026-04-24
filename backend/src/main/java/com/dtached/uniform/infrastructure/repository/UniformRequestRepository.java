package com.dtached.uniform.infrastructure.repository;

import com.dtached.uniform.domain.entity.UniformRequest;
import com.dtached.uniform.domain.enums.UniformRequestStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UniformRequestRepository extends JpaRepository<UniformRequest, Long> {

    @Query("""
        SELECT r FROM UniformRequest r
        LEFT JOIN FETCH r.roster
        WHERE r.id = :id
    """)
    Optional<UniformRequest> findByIdWithRoster(@Param("id") Long id);

    @Query("""
        SELECT r FROM UniformRequest r
        WHERE r.team.id = :teamId
          AND r.status NOT IN (
            com.dtached.uniform.domain.enums.UniformRequestStatus.DRAFT,
            com.dtached.uniform.domain.enums.UniformRequestStatus.DELIVERED,
            com.dtached.uniform.domain.enums.UniformRequestStatus.CANCELLED
          )
        ORDER BY r.createdAt DESC
    """)
    List<UniformRequest> findActiveForTeam(@Param("teamId") Long teamId);

    @Query("""
        SELECT r FROM UniformRequest r
        WHERE r.team.id = :teamId
          AND r.status = com.dtached.uniform.domain.enums.UniformRequestStatus.DRAFT
    """)
    Optional<UniformRequest> findCurrentDraftForTeam(@Param("teamId") Long teamId);

    List<UniformRequest> findByStatusOrderByCreatedAtAsc(UniformRequestStatus status);
    List<UniformRequest> findAllByOrderByCreatedAtDesc();

    /** Count uniform requests in a given status — powers the admin-nav pending badge. */
    long countByStatus(UniformRequestStatus status);

    /**
     * All non-DRAFT uniform requests for a team, newest first by
     * {@code submittedAt} (falling back to {@code createdAt} for rows that
     * never left DRAFT and were later backfilled). Powers the coach "my
     * uniform orders" history tab.
     */
    @Query("""
        SELECT r FROM UniformRequest r
        WHERE r.team.id = :teamId
          AND r.status <> com.dtached.uniform.domain.enums.UniformRequestStatus.DRAFT
        ORDER BY COALESCE(r.submittedAt, r.createdAt) DESC
    """)
    List<UniformRequest> findHistoryForTeam(@Param("teamId") Long teamId);

    /**
     * Find a uniform request by the Stripe-linked Payment row id. Used by
     * {@code UniformPaidListener} to route a {@code PaymentFulfilled} event
     * back to the right request.
     */
    Optional<UniformRequest> findByPayment_Id(Long paymentId);
}
