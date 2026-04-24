package com.dtached.event.infrastructure.repository;

import com.dtached.event.domain.entity.StandingsEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repository for {@link StandingsEntry}.
 *
 * <p>The three-key lookup ({@link #findByEventIdAndTeamIdAndDivisionId}) uses a
 * custom JPQL query because JPQL's {@code = :param} binding does not match a
 * NULL column when {@code :param} is also NULL — without explicit IS NULL handling
 * the query would return empty for teams that belong to no division.
 *
 * <p>Issue #736 — Tournament v2 B.1.
 */
@Repository
public interface StandingsEntryRepository extends JpaRepository<StandingsEntry, Long> {

    List<StandingsEntry> findByEventId(Long eventId);

    List<StandingsEntry> findByEventIdAndDivisionId(Long eventId, Long divisionId);

    @Query("""
            SELECT s FROM StandingsEntry s
            WHERE s.event.id = :eventId
              AND s.team.id  = :teamId
              AND ((:divisionId IS NULL AND s.division IS NULL)
                   OR s.division.id = :divisionId)
            """)
    Optional<StandingsEntry> findByEventIdAndTeamIdAndDivisionId(
            @Param("eventId")    Long eventId,
            @Param("teamId")     Long teamId,
            @Param("divisionId") Long divisionId);
}
