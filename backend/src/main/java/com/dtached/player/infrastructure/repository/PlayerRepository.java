package com.dtached.player.infrastructure.repository;

import com.dtached.player.domain.entity.Player;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PlayerRepository extends JpaRepository<Player, Long> {

    List<Player> findByUserId(Long userId);

    /**
     * All of a user's player rows with their {@code team} eager-fetched in one
     * query — backs {@code getPlayerTeams} so the team grouping needs no per-row
     * lazy load. {@code LEFT JOIN FETCH} keeps team-less rows (the caller filters).
     */
    @Query("SELECT p FROM Player p LEFT JOIN FETCH p.team WHERE p.user.id = :userId")
    List<Player> findByUserIdWithTeam(@org.springframework.data.repository.query.Param("userId") Long userId);

    Optional<Player> findFirstByUserId(Long userId);

    Optional<Player> findByUserIdAndTeamId(Long userId, Long teamId);

    List<Player> findByTeamId(Long teamId);

    List<Player> findByStatus(String status);

    // Free agents filtered by position
    List<Player> findByStatusAndPosition(String status, String position);

    // Verified free agents only (for coach search)
    List<Player> findByStatusAndIsVerifiedAndOpenToOffers(String status, Boolean isVerified, Boolean openToOffers);
    List<Player> findByStatusAndIsVerifiedAndOpenToOffersAndPosition(String status, Boolean isVerified, Boolean openToOffers, String position);
    // With visibility filter
    List<Player> findByStatusAndIsVerifiedAndOpenToOffersAndFreeAgentVisible(String status, Boolean isVerified, Boolean openToOffers, Boolean freeAgentVisible);
    List<Player> findByStatusAndIsVerifiedAndOpenToOffersAndFreeAgentVisibleAndPosition(String status, Boolean isVerified, Boolean openToOffers, Boolean freeAgentVisible, String position);

    Optional<Player> findByWaiverEnvelopeId(String waiverEnvelopeId);
    Optional<Player> findByPlayerTag(String playerTag);
    Optional<Player> findByUser(com.dtached.auth.domain.entity.User user);

    // D.3 public player page + F.7 public scouting share — hydrated slug lookup
    // with LEFT JOIN FETCH p.team to avoid N+1 when callers read player.getTeam().
    @Query("""
            SELECT p FROM Player p
            LEFT JOIN FETCH p.team
            WHERE p.scoutingSlug = :slug
            """)
    Optional<Player> findByScoutingSlugHydrated(@org.springframework.data.repository.query.Param("slug") String slug);

    // Efficient count queries for dashboard stats
    long countByIsVerifiedFalse();
    long countByStatus(String status);
    List<Player> findByMembershipStatus(String membershipStatus);

    /**
     * Count of "real" players for the admin overview KPI tile: rows that have
     * completed onboarding (linked to a user account and have a DOB filled in).
     * Excludes orphaned/placeholder rows that would otherwise inflate the
     * Players tile and overlap 1:1 with the Free Agents tile.
     *
     * <p>Soft-deleted rows are filtered automatically by the class-level
     * {@code @SQLRestriction("deleted_at IS NULL")} on {@code SoftDeletableEntity}.
     */
    @Query("SELECT COUNT(p) FROM Player p WHERE p.user IS NOT NULL AND p.dob IS NOT NULL")
    long countOnboardedPlayers();

    @Query("SELECT p FROM Player p JOIN FETCH p.user WHERE p.user IS NOT NULL AND (p.height IS NULL OR p.weight IS NULL OR p.bio IS NULL OR p.photoUrl IS NULL)")
    List<Player> findPlayersWithIncompleteProfiles();

    /**
     * Every player with their {@code user} (for email) and {@code team}
     * eager-fetched in a single query — backs the admin contact-sheet
     * export. {@code LEFT JOIN FETCH} so team-less free agents are still
     * returned. Both associations are single-valued, so no DISTINCT is
     * needed. Caller orders/groups by team in memory.
     */
    @Query("SELECT p FROM Player p LEFT JOIN FETCH p.user LEFT JOIN FETCH p.team")
    List<Player> findAllForContactSheet();
}
