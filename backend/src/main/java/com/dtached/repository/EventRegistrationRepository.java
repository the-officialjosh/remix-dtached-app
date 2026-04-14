package com.dtached.repository;

import com.dtached.model.EventRegistration;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface EventRegistrationRepository extends JpaRepository<EventRegistration, Long> {

    @EntityGraph(attributePaths = {"event", "team", "division", "selectedPackage"})
    List<EventRegistration> findByEventId(Long eventId);

    @EntityGraph(attributePaths = {"event", "division", "selectedPackage"})
    List<EventRegistration> findByTeamId(Long teamId);

    Optional<EventRegistration> findByEventIdAndTeamId(Long eventId, Long teamId);

    @EntityGraph(attributePaths = {"event", "team", "division", "selectedPackage"})
    List<EventRegistration> findByEventIdAndStatus(Long eventId, String status);

    long countByEventId(Long eventId);

    /**
     * Single-query checkout hydration — used by
     * {@code com.dtached.event.adapter.EventGatewayAdapter} to populate a
     * {@code CheckoutContext} without triggering lazy-load traversal.
     *
     * <p>The explicit {@code JOIN FETCH}es replace 3-4 separate queries when
     * Payment used to read {@code reg.getEvent()}, {@code reg.getTeam()},
     * {@code reg.getSelectedPackage()} through lazy associations.</p>
     */
    @Query("SELECT r FROM EventRegistration r "
            + "JOIN FETCH r.event "
            + "JOIN FETCH r.team "
            + "LEFT JOIN FETCH r.selectedPackage "
            + "WHERE r.id = :id")
    Optional<EventRegistration> findByIdWithEventTeamPackage(Long id);
}
