package com.dtached.registration.infrastructure.repository;

import com.dtached.registration.domain.entity.PlayerEventRegistration;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface PlayerEventRegistrationRepository extends JpaRepository<PlayerEventRegistration, Long> {
    List<PlayerEventRegistration> findByEventId(Long eventId);
    List<PlayerEventRegistration> findByUserId(Long userId);
    Optional<PlayerEventRegistration> findByEventIdAndUserId(Long eventId, Long userId);
    long countByEventId(Long eventId);

    long countByEventPackageId(Long packageId);

    long countByDivisionId(Long divisionId);

    @Modifying
    @Query("DELETE FROM PlayerEventRegistration p WHERE p.eventPackage.id = :packageId")
    int deleteByEventPackageId(Long packageId);

    boolean existsByPlayer_IdAndEvent_Id(Long playerId, Long eventId);

    Optional<PlayerEventRegistration> findByPlayer_IdAndEvent_Id(Long playerId, Long eventId);
}
