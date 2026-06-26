package com.dtached.player.application.service;

import com.dtached.auth.application.service.UserService;
import com.dtached.auth.domain.entity.User;
import com.dtached.player.api.response.PlayerDTO;
import com.dtached.player.domain.entity.Player;
import com.dtached.player.infrastructure.mapper.PlayerMapper;
import com.dtached.player.infrastructure.repository.PlayerDivisionAssignmentRepository;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.registration.api.request.PlayerRegistrationRequest;
import com.dtached.shared.domain.enums.DivisionAssignmentStatus;
import com.dtached.team.api.response.TeamDTO;
import com.dtached.team.application.service.TeamService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Core player CRUD + lookup surface:
 * registration, self lookups (getMyPlayer, getMyTeam, findByUserEmail),
 * tag lookup, list/count reads for dashboards and staff views.
 *
 * <p>Split out of {@link PlayerService} as part of W6 (issue #681). The
 * public contract mirrors the original facade methods so every existing
 * caller is unaffected; see {@link PlayerService} for the forwarding
 * surface retained for backwards compatibility.
 */
@Service
@RequiredArgsConstructor
public class PlayerCrudService {

    private final PlayerRepository playerRepository;
    private final PlayerMapper playerMapper;
    private final UserService userService;
    private final TeamService teamService;
    private final PlayerDivisionAssignmentRepository playerDivisionAssignmentRepository;
    private final MinorPrivacyService minorPrivacyService;

    @Transactional
    public PlayerDTO registerPlayer(String email, PlayerRegistrationRequest request) {
        User user = userService.findByEmail(email);

        // Check if user already has a player profile
        if (playerRepository.findFirstByUserId(user.getId()).isPresent()) {
            throw new IllegalStateException("You already have a player profile");
        }

        Player.PlayerBuilder builder = Player.builder()
                .user(user)
                .firstName(request.getFirstName().trim())
                .lastName(request.getLastName().trim())
                .dob(request.getDob())
                .gender(request.getGender())
                .position(request.getPosition())
                .height(request.getHeight())
                .weight(request.getWeight())
                .city(request.getCity())
                .provinceState(request.getProvince())
                .eventType(request.getEventType())
                .planPackage(request.getPlanPackage())
                .jerseySize(request.getJerseySize())
                .shortsSize(request.getShortsSize())
                .bio(request.getBio())
                .preferredDivision(request.getPreferredDivision())
                .number(request.getJerseyNumber())
                .photoUrl(request.getPhotoUrl())
                .cardPhotoUrl(request.getCardPhotoUrl())
                .videoUrl(request.getVideoUrl())
                .status("FREE_AGENT");

        // Auto-generate permanent player tag
        String playerTag = com.dtached.shared.util.TagGenerator.generate();
        builder.playerTag(playerTag);

        Player player = playerRepository.save(builder.build());

        // Players now join teams via division invite codes (InviteController).
        // The legacy team-level invite code join flow has been removed.

        // D.6 (#766): apply minor-safety privacy defaults if dob < 18.
        // Best-effort — exceptions are swallowed inside the service so a
        // privacy-row failure never rolls back the player registration.
        minorPrivacyService.enforceMinorDefaults(player);

        return playerMapper.toDTO(player);
    }

    public PlayerDTO getMyPlayer(String email) {
        User user = userService.findByEmail(email);

        Player player = resolveMyPlayer(user)
                .orElseThrow(() -> new RuntimeException("No player profile found. Register as a player first."));

        PlayerDTO dto = playerMapper.toDTO(player);

        // Enrich with all active division names (#962); divisionName = first sorted.
        var assignments = playerDivisionAssignmentRepository.findByPlayerIdAndStatus(
                player.getId(), DivisionAssignmentStatus.ACTIVE);
        List<String> names = assignments.stream()
                .map(a -> a.getDivision().getName())
                .filter(java.util.Objects::nonNull)
                .distinct()
                .sorted()
                .toList();
        dto.setDivisionNames(names);
        if (!names.isEmpty()) {
            dto.setDivisionName(names.get(0));
        }

        return dto;
    }

    /**
     * Get the authenticated player's own team details (with roster + divisions).
     * Returns null if the player is not on a team.
     * Roster is filtered to only include players in the same division(s) as the requesting player.
     */
    public TeamDTO getMyTeam(String email) {
        User user = userService.findByEmail(email);
        Player player = resolveMyPlayer(user)
                .orElseThrow(() -> new RuntimeException("No player profile found"));
        if (player.getTeam() == null) return null;

        TeamDTO dto = teamService.getTeamWithRoster(player.getTeam());

        // Get the requesting player's active division names
        var myAssignments = playerDivisionAssignmentRepository.findByPlayerIdAndStatus(
                player.getId(), DivisionAssignmentStatus.ACTIVE);
        if (!myAssignments.isEmpty() && dto.getRoster() != null) {
            Set<String> myDivisions = myAssignments.stream()
                    .map(a -> a.getDivision().getName())
                    .collect(Collectors.toSet());

            // Filter roster: keep players sharing ANY active division with the requester (#962).
            // Prefer the full divisionNames set (a teammate can sit in more than one division);
            // fall back to the single divisionName when the set isn't populated. Mirrors the
            // frontend playerMatchesDivision helper and keeps callers that only set the primary
            // name (DTOs not run through enrichRosterDivisions) working.
            List<PlayerDTO> filtered = dto.getRoster().stream()
                    .filter(p -> {
                        List<String> divs = (p.getDivisionNames() != null && !p.getDivisionNames().isEmpty())
                                ? p.getDivisionNames()
                                : (p.getDivisionName() != null ? List.of(p.getDivisionName()) : List.of());
                        return divs.stream().anyMatch(myDivisions::contains);
                    })
                    .collect(Collectors.toList());
            dto.setRoster(filtered);
        }

        return dto;
    }

    public PlayerDTO getPlayerByTag(String tag) {
        Player player = playerRepository.findByPlayerTag(tag.trim().toUpperCase())
                .orElseThrow(() -> new RuntimeException("No player found with tag: " + tag));
        return playerMapper.toDTO(player);
    }

    /**
     * Resolves a User email to the corresponding Player entity.
     * Single shared lookup used by DocuSignService and TransferService.
     */
    public Player findByUserEmail(String email) {
        User user = userService.findByEmail(email);
        return playerRepository.findFirstByUserId(user.getId())
                .orElseThrow(() -> new RuntimeException("No player profile found"));
    }

    /**
     * Pick the canonical Player row for a user when the table holds multiple
     * (e.g. an onboarding stub plus per-team rows, or a leftover REJECTED row).
     *
     * <p>Priority: ACTIVE on a team → APPROVED_PENDING_PAYMENT on a team →
     * PENDING_APPROVAL on a team → first row by PK (genuine free agent / stub).
     *
     * <p>Shared by {@link #getMyPlayer} and {@link #getMyTeam} so the two
     * endpoints can never disagree on which row represents the player.
     */
    Optional<Player> resolveMyPlayer(User user) {
        List<Player> rows = playerRepository.findByUserId(user.getId());
        if (rows.isEmpty()) return Optional.empty();
        return rows.stream()
                .filter(p -> p.getTeam() != null)
                .min(Comparator.comparingInt(p -> membershipRank(p.getMembershipStatus())))
                .filter(p -> membershipRank(p.getMembershipStatus()) < Integer.MAX_VALUE)
                .or(() -> rows.stream().min(Comparator.comparing(Player::getId)));
    }

    private static int membershipRank(String status) {
        if ("ACTIVE".equals(status)) return 0;
        if ("APPROVED_PENDING_PAYMENT".equals(status)) return 1;
        if ("PENDING_APPROVAL".equals(status)) return 2;
        return Integer.MAX_VALUE;
    }

    /** Total player count — used by dashboard aggregations. */
    @Transactional(readOnly = true)
    public long countAll() {
        return playerRepository.count();
    }

    /**
     * Count of fully onboarded players (linked user account + DOB filled in).
     * Backs the admin Overview "Players" KPI tile so the headline number
     * reflects real rostered humans, not orphaned/placeholder rows that would
     * otherwise overlap 1:1 with the Free Agents tile.
     */
    @Transactional(readOnly = true)
    public long countOnboarded() {
        return playerRepository.countOnboardedPlayers();
    }

    /** Count of unverified players — used by staff/admin dashboards. */
    @Transactional(readOnly = true)
    public long countUnverified() {
        return playerRepository.countByIsVerifiedFalse();
    }

    /** Count of players with a given status — used by dashboard aggregations. */
    @Transactional(readOnly = true)
    public long countByStatus(String status) {
        return playerRepository.countByStatus(status);
    }

    /**
     * Returns all player entities for staff/admin list views.
     * Callers map to their own DTO shape (e.g. StaffPlayerDTO via StaffMapper).
     */
    @Transactional(readOnly = true)
    public List<Player> findAll() {
        return playerRepository.findAll();
    }

    /**
     * Load a player entity by id — used by staff flows that need to attach
     * the player to another record (e.g. media association).
     */
    @Transactional(readOnly = true)
    public Player findById(Long playerId) {
        return playerRepository.findById(playerId)
                .orElseThrow(() -> new RuntimeException("Player not found"));
    }

    /**
     * Idempotently provision a minimal Player row for {@code user}. No-op if a
     * Player already exists for the user. Called whenever a user's role is set
     * or changed to {@code PLAYER} so the admin People drawer, profile wizard,
     * and stats views all have a row to load from the first click — previously
     * the row was only created lazily inside {@link ProfileService} on first
     * profile update, and users who selected PLAYER then abandoned onboarding
     * rendered as orphans with no Player tab (#733).
     */
    @Transactional
    public Player ensurePlayerForUser(User user) {
        return playerRepository.findFirstByUserId(user.getId()).orElseGet(() ->
                playerRepository.save(Player.builder()
                        .user(user)
                        .firstName(user.getFirstName())
                        .lastName(user.getLastName())
                        .status("FREE_AGENT")
                        .isVerified(false)
                        .playerTag(com.dtached.shared.util.TagGenerator.generate())
                        .build())
        );
    }
}
