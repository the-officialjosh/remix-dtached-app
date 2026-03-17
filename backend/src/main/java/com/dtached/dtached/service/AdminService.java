package com.dtached.dtached.service;

import com.dtached.dtached.dto.*;
import com.dtached.dtached.mapper.GameMapper;
import com.dtached.dtached.mapper.PlayerMapper;
import com.dtached.dtached.mapper.TeamMapper;
import com.dtached.dtached.model.Game;
import com.dtached.dtached.model.Player;
import com.dtached.dtached.model.Team;
import com.dtached.dtached.model.User;
import com.dtached.dtached.model.enums.UserRole;
import com.dtached.dtached.repository.*;
import com.dtached.dtached.util.TagGenerator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class AdminService {

    private final UserRepository userRepository;
    private final TeamRepository teamRepository;
    private final PlayerRepository playerRepository;
    private final GameRepository gameRepository;
    private final TeamStaffRepository teamStaffRepository;
    private final CoachApplicationRepository coachApplicationRepository;
    private final EventRepository eventRepository;
    private final GameMapper gameMapper;
    private final TeamMapper teamMapper;
    private final PlayerMapper playerMapper;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    public DashboardStatsDTO getDashboardStats() {
        return DashboardStatsDTO.builder()
                .totalUsers(userRepository.count())
                .totalTeams(teamRepository.count())
                .totalPlayers(playerRepository.count())
                .pendingTeams(teamRepository.countByStatus("PENDING"))
                .freeAgents(playerRepository.countByStatus("FREE_AGENT"))
                .activeGames(gameRepository.findByStatus("live").size())
                .pendingCoachApps(coachApplicationRepository.countByStatus("APPLIED"))
                .unverifiedPlayers(playerRepository.countByIsVerifiedFalse())
                .totalEvents(eventRepository.count())
                .build();
    }

    public List<TeamDTO> getAllTeams() {
        return teamMapper.toDTOList(teamRepository.findAll());
    }

    public List<GameDTO> getAllGames() {
        return gameMapper.toDTOList(gameRepository.findAll());
    }

    @Transactional
    public TeamDTO createTeam(AdminTeamUpsertRequest data) {
        Team team = Team.builder()
                .name(requireText(data.getName(), "Team name"))
                .type(defaultText(data.getType(), "7v7"))
                .division(defaultText(data.getDivision(), "Elite"))
                .city(blankToNull(data.getCity()))
                .provinceState(blankToNull(data.getProvinceState()))
                .bio(blankToNull(data.getBio()))
                .status("APPROVED")
                .teamTag(TagGenerator.generate())
                .inviteCode(generateUniqueInviteCode())
                .build();

        Team saved = teamRepository.save(team);
        auditService.logAction("TEAMS", saved.getId(), "CREATE", null, null,
                "Admin created team: " + saved.getName());
        return teamMapper.toDTO(saved);
    }

    @Transactional
    public TeamDTO approveTeam(Long teamId) {
        Team team = teamRepository.findById(teamId)
                .orElseThrow(() -> new RuntimeException("Team not found"));

        team.setStatus("APPROVED");

        // Generate invite code if not set
        if (team.getInviteCode() == null || team.getInviteCode().isBlank()) {
            team.setInviteCode(generateUniqueInviteCode());
        }
        if (team.getTeamTag() == null || team.getTeamTag().isBlank()) {
            team.setTeamTag(TagGenerator.generate());
        }

        teamRepository.save(team);
        auditService.logAction("TEAMS", teamId, "APPROVE", null, null,
                "Admin approved team: " + team.getName());
        return teamMapper.toDTO(team);
    }

    @Transactional
    public TeamDTO updateTeam(Long teamId, AdminTeamUpsertRequest data) {
        Team team = teamRepository.findById(teamId)
                .orElseThrow(() -> new RuntimeException("Team not found"));

        if (data.getName() != null && !data.getName().isBlank()) team.setName(data.getName().trim());
        if (data.getType() != null && !data.getType().isBlank()) team.setType(data.getType().trim());
        if (data.getDivision() != null && !data.getDivision().isBlank()) team.setDivision(data.getDivision().trim());
        if (data.getCity() != null) team.setCity(blankToNull(data.getCity()));
        if (data.getProvinceState() != null) team.setProvinceState(blankToNull(data.getProvinceState()));
        if (data.getBio() != null) team.setBio(blankToNull(data.getBio()));

        TeamDTO result = teamMapper.toDTO(teamRepository.save(team));
        auditService.logAction("TEAMS", teamId, "UPDATE", null, null,
                "Admin updated team: " + team.getName());
        return result;
    }

    @Transactional
    public TeamDTO rejectTeam(Long teamId) {
        Team team = teamRepository.findById(teamId)
                .orElseThrow(() -> new RuntimeException("Team not found"));

        team.setStatus("REJECTED");
        teamRepository.save(team);
        auditService.logAction("TEAMS", teamId, "REJECT", null, null,
                "Admin rejected team: " + team.getName());
        return teamMapper.toDTO(team);
    }

    @Transactional
    public PlayerDTO createPlayer(AdminPlayerUpsertRequest data) {
        Team team = resolveTeam(data.getTeamId());
        Player player = Player.builder()
                .firstName(requireText(data.getFirstName(), "First name"))
                .lastName(requireText(data.getLastName(), "Last name"))
                .position(blankToNull(data.getPosition()))
                .number(data.getJerseyNumber())
                .team(team)
                .dob(blankToNull(data.getDob()))
                .gender(blankToNull(data.getGender()))
                .status(team != null ? "ON_TEAM" : "FREE_AGENT")
                .playerTag(TagGenerator.generate())
                .isVerified(false)
                .jerseyConfirmed(false)
                .openToOffers(false)
                .build();

        Player saved = playerRepository.save(player);
        auditService.logAction("PLAYERS", saved.getId(), "CREATE", null, null,
                "Admin created player: " + saved.getFirstName() + " " + saved.getLastName());
        return playerMapper.toDTO(saved);
    }

    @Transactional
    public PlayerDTO updatePlayer(Long playerId, AdminPlayerUpsertRequest data) {
        Player player = playerRepository.findById(playerId)
                .orElseThrow(() -> new RuntimeException("Player not found"));

        if (data.getFirstName() != null && !data.getFirstName().isBlank()) player.setFirstName(data.getFirstName().trim());
        if (data.getLastName() != null && !data.getLastName().isBlank()) player.setLastName(data.getLastName().trim());
        if (data.getPosition() != null) player.setPosition(blankToNull(data.getPosition()));
        if (data.getJerseyNumber() != null) player.setNumber(data.getJerseyNumber());
        if (data.getDob() != null) player.setDob(blankToNull(data.getDob()));
        if (data.getGender() != null) player.setGender(blankToNull(data.getGender()));
        if (data.getTeamId() != null || player.getTeam() != null) {
            Team team = resolveTeam(data.getTeamId());
            player.setTeam(team);
            player.setStatus(team != null ? "ON_TEAM" : "FREE_AGENT");
        }

        playerRepository.save(player);
        auditService.logAction("PLAYERS", playerId, "UPDATE", null, null,
                "Admin updated player: " + player.getFirstName() + " " + player.getLastName());
        return playerMapper.toDTO(player);
    }

    @Transactional
    public GameDTO createOrUpdateGame(GameDTO data) {
        boolean isNew = data.getId() == null;
        Game game;
        if (!isNew) {
            game = gameRepository.findById(data.getId())
                    .orElseThrow(() -> new RuntimeException("Game not found"));
        } else {
            game = new Game();
        }

        if (data.getHomeTeamId() != null) {
            game.setHomeTeam(teamRepository.findById(data.getHomeTeamId())
                    .orElseThrow(() -> new RuntimeException("Home team not found")));
        }
        if (data.getAwayTeamId() != null) {
            game.setAwayTeam(teamRepository.findById(data.getAwayTeamId())
                    .orElseThrow(() -> new RuntimeException("Away team not found")));
        }
        if (data.getField() != null) game.setField(data.getField());
        if (data.getType() != null) game.setType(data.getType());
        if (data.getStatus() != null) game.setStatus(data.getStatus());
        if (data.getHomeScore() != null) game.setHomeScore(data.getHomeScore());
        if (data.getAwayScore() != null) game.setAwayScore(data.getAwayScore());
        if (data.getStartTime() != null && !data.getStartTime().isBlank()) {
            try {
                game.setStartTime(LocalDateTime.parse(data.getStartTime().trim()));
            } catch (DateTimeParseException ex) {
                throw new IllegalArgumentException("Invalid game start time");
            }
        }
        if (game.getStartTime() == null) game.setStartTime(LocalDateTime.now());

        Game saved = gameRepository.save(game);
        auditService.logAction("GAMES", saved.getId(), isNew ? "CREATE" : "UPDATE", null, null,
                "Admin " + (isNew ? "created" : "updated") + " game #" + saved.getId());
        return gameMapper.toDTO(saved);
    }

    @Transactional
    public void updatePlayerStats(Long playerId, java.util.Map<String, Integer> stats) {
        Player player = playerRepository.findById(playerId)
                .orElseThrow(() -> new RuntimeException("Player not found"));

        stats.forEach((key, value) -> {
            switch (key) {
                case "totalYards" -> player.setTotalYards(value);
                case "totalCatches" -> player.setTotalCatches(value);
                case "totalInterceptions" -> player.setTotalInterceptions(value);
                case "totalTouchdowns" -> player.setTotalTouchdowns(value);
                case "totalPassYards" -> player.setTotalPassYards(value);
                case "totalPassAttempts" -> player.setTotalPassAttempts(value);
                case "totalPassCompletions" -> player.setTotalPassCompletions(value);
                case "totalSacks" -> player.setTotalSacks(value);
            }
        });

        playerRepository.save(player);
        auditService.logAction("PLAYERS", playerId, "UPDATE", null, null,
                "Admin updated stats for: " + player.getFirstName() + " " + player.getLastName());
    }

    private Team resolveTeam(Long teamId) {
        if (teamId == null) return null;
        return teamRepository.findById(teamId)
                .orElseThrow(() -> new RuntimeException("Team not found"));
    }

    private String requireText(String value, String label) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(label + " is required");
        }
        return value.trim();
    }

    private String defaultText(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value.trim();
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private String generateUniqueInviteCode() {
        String code;
        do {
            code = TagGenerator.generate();
        } while (teamRepository.existsByInviteCode(code));
        return code;
    }

    // ─── Delete Operations ───

    @Transactional
    public void deleteUser(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));
        String email = user.getEmail();
        // Remove staff relationships
        teamStaffRepository.findByUserId(userId).forEach(teamStaffRepository::delete);
        // Remove player profile if linked
        playerRepository.findByUser(user).ifPresent(playerRepository::delete);
        userRepository.delete(user);
        auditService.logAction("USERS", userId, "DELETE", null, null,
                "Admin deleted user: " + email);
        log.info("🗑️ USER DELETED: {} (id={})", email, userId);
    }

    @Transactional
    public void deleteTeam(Long teamId) {
        Team team = teamRepository.findById(teamId)
                .orElseThrow(() -> new RuntimeException("Team not found"));
        String teamName = team.getName();
        // Remove staff links
        teamStaffRepository.findByTeamId(teamId).forEach(teamStaffRepository::delete);
        // Unlink players from team
        playerRepository.findByTeamId(teamId).forEach(p -> {
            p.setTeam(null);
            p.setStatus("FREE_AGENT");
            playerRepository.save(p);
        });
        teamRepository.delete(team);
        auditService.logAction("TEAMS", teamId, "DELETE", null, null,
                "Admin deleted team: " + teamName);
        log.info("🗑️ TEAM DELETED: {} (id={})", teamName, teamId);
    }

    @Transactional
    public void deletePlayer(Long playerId) {
        Player player = playerRepository.findById(playerId)
                .orElseThrow(() -> new RuntimeException("Player not found"));
        String name = player.getFirstName() + " " + player.getLastName();
        playerRepository.delete(player);
        auditService.logAction("PLAYERS", playerId, "DELETE", null, null,
                "Admin deleted player: " + name);
        log.info("🗑️ PLAYER DELETED: {} (id={})", name, playerId);
    }

    // ─── User Detail ───

    public AdminUserDetailDTO getUserDetail(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));

        // Team memberships
        var staffEntries = teamStaffRepository.findByUserId(userId);
        List<AdminUserDetailDTO.TeamMembershipDTO> teams = staffEntries.stream()
                .map(s -> AdminUserDetailDTO.TeamMembershipDTO.builder()
                        .teamId(s.getTeam().getId())
                        .teamName(s.getTeam().getName())
                        .role(s.getRole().name())
                        .build())
                .toList();

        // Player profile
        AdminUserDetailDTO.PlayerProfileDTO playerProfile = playerRepository.findByUser(user)
                .map(p -> AdminUserDetailDTO.PlayerProfileDTO.builder()
                        .playerId(p.getId())
                        .position(p.getPosition())
                        .status(p.getStatus())
                        .isVerified(p.getIsVerified())
                        .teamName(p.getTeam() != null ? p.getTeam().getName() : null)
                        .build())
                .orElse(null);

        return AdminUserDetailDTO.builder()
                .id(user.getId())
                .email(user.getEmail())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .role(user.getRole() != null ? user.getRole().name() : null)
                .isActive(user.getIsActive())
                .emailConfirmed(user.getEmailConfirmed())
                .mustResetPassword(user.getMustResetPassword())
                .userTag(user.getUserTag())
                .photoUrl(user.getPhotoUrl())
                .createdAt(user.getCreatedAt())
                .teamMemberships(teams)
                .playerProfile(playerProfile)
                .build();
    }

    // ─── Admin Role Management ───

    @Transactional
    public void changeUserRole(Long userId, UserRole newRole) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));
        String oldRole = user.getRole() != null ? user.getRole().name() : "NONE";
        user.setRole(newRole);
        userRepository.save(user);
        auditService.logAction("USERS", userId, "ROLE_CHANGE", null, null,
                "Admin changed role for " + user.getEmail() + ": " + oldRole + " → " + newRole);
        log.info("✅ USER ROLE CHANGED: {} → {}", user.getEmail(), newRole);
    }

    // ─── Admin Password Reset ───

    @Transactional
    public void adminResetUserPassword(Long userId, String tempPassword) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));
        if (tempPassword == null || tempPassword.length() < 8) {
            throw new IllegalArgumentException("Temporary password must be at least 8 characters");
        }
        user.setPasswordHash(passwordEncoder.encode(tempPassword));
        user.setMustResetPassword(true);
        userRepository.save(user);
        auditService.logAction("USERS", userId, "PASSWORD_RESET", null, null,
                "Admin reset password for: " + user.getEmail());
        log.info("🔑 ADMIN RESET PASSWORD: {} (id={})", user.getEmail(), userId);
    }
}
