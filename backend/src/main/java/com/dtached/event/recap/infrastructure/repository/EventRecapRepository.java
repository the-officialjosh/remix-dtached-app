package com.dtached.event.recap.infrastructure.repository;

import com.dtached.event.recap.domain.entity.EventRecap;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface EventRecapRepository extends JpaRepository<EventRecap, Long> {

    Optional<EventRecap> findByEvent_Id(Long eventId);

    boolean existsByEvent_Id(Long eventId);
}
