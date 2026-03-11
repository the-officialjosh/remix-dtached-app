package com.dtached.dtached.repository;

import com.dtached.dtached.model.EventRegistrationPlayer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface EventRegistrationPlayerRepository extends JpaRepository<EventRegistrationPlayer, Long> {
    List<EventRegistrationPlayer> findByEventRegistrationId(Long eventRegistrationId);
    List<EventRegistrationPlayer> findByPlayerId(Long playerId);
}
