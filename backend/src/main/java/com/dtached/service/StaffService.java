package com.dtached.service;

import com.dtached.dto.MediaDTO;
import com.dtached.dto.StaffCoachAppDTO;
import com.dtached.dto.StaffDashboardDTO;
import com.dtached.dto.StaffGameDTO;
import com.dtached.dto.StaffPlayerDTO;
import com.dtached.dto.StaffRecentUserDTO;
import com.dtached.dto.StaffTeamDTO;
import com.dtached.mapper.MediaMapper;
import com.dtached.mapper.StaffMapper;
import com.dtached.model.Game;
import com.dtached.model.Media;
import com.dtached.model.User;
import com.dtached.repository.CoachApplicationRepository;
import com.dtached.repository.EventRepository;
import com.dtached.repository.GameRepository;
import com.dtached.repository.MediaRepository;
import com.dtached.repository.PlayerRepository;
import com.dtached.repository.TeamRepository;
import com.dtached.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class StaffService {

    private final CoachApplicationRepository coachApplicationRepository;
    private final EventRepository eventRepository;
    private final GameRepository gameRepository;
    private final MediaRepository mediaRepository;
    private final PlayerRepository playerRepository;
    private final TeamRepository teamRepository;
    private final UserRepository userRepository;
    private final MediaMapper mediaMapper;
    private final StaffMapper staffMapper;

    /**
     * Update livestream URL and live scores for a game.
     */
    @Transactional
    public void updateLivestream(Long gameId, Map<String, Object> data) {
        Game game = gameRepository.findById(gameId)
                .orElseThrow(() -> new RuntimeException("Game not found"));

        if (data.containsKey("streamUrl")) {
            game.setStreamUrl((String) data.get("streamUrl"));
        }
        if (data.containsKey("status")) {
            game.setStatus((String) data.get("status"));
        }
        if (data.containsKey("homeScore")) {
            game.setHomeScore((Integer) data.get("homeScore"));
        }
        if (data.containsKey("awayScore")) {
            game.setAwayScore((Integer) data.get("awayScore"));
        }
        if (data.containsKey("possessionTeamId")) {
            game.setPossessionTeamId(Long.valueOf(data.get("possessionTeamId").toString()));
        }
        if (data.containsKey("currentDown")) {
            game.setCurrentDown((Integer) data.get("currentDown"));
        }
        if (data.containsKey("distance")) {
            game.setDistance((String) data.get("distance"));
        }
        if (data.containsKey("yardLine")) {
            game.setYardLine((String) data.get("yardLine"));
        }

        gameRepository.save(game);
    }

    /**
     * Upload media (photo/video URL) linked to player and/or team.
     */
    @Transactional
    public MediaDTO uploadMedia(String email, Map<String, Object> data) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        Media.MediaBuilder builder = Media.builder()
                .url((String) data.get("url"))
                .type(data.getOrDefault("type", "photo").toString())
                .isPremium(Boolean.valueOf(data.getOrDefault("isPremium", false).toString()))
                .uploadedBy(user);

        if (data.containsKey("playerId")) {
            Long playerId = Long.valueOf(data.get("playerId").toString());
            builder.player(playerRepository.findById(playerId)
                    .orElseThrow(() -> new RuntimeException("Player not found")));
        }
        if (data.containsKey("teamId")) {
            Long teamId = Long.valueOf(data.get("teamId").toString());
            builder.team(teamRepository.findById(teamId)
                    .orElseThrow(() -> new RuntimeException("Team not found")));
        }
        if (data.containsKey("eventId")) {
            Long eventId = Long.valueOf(data.get("eventId").toString());
            builder.event(eventRepository.findById(eventId)
                    .orElseThrow(() -> new RuntimeException("Event not found")));
        }
        if (data.containsKey("caption")) {
            builder.caption((String) data.get("caption"));
        }
        if (data.containsKey("album")) {
            builder.album((String) data.get("album"));
        }
        if (data.containsKey("tags")) {
            builder.tags((String) data.get("tags"));
        }

        Media media = mediaRepository.save(builder.build());
        return mediaMapper.toDTO(media);
    }

    /** Aggregate counts for the staff dashboard. */
    public StaffDashboardDTO getDashboard() {
        return StaffDashboardDTO.builder()
                .totalUsers(userRepository.count())
                .totalTeams(teamRepository.count())
                .totalPlayers(playerRepository.count())
                .totalGames(gameRepository.count())
                .unverifiedPlayers(playerRepository.countByIsVerifiedFalse())
                .build();
    }

    /** Read-only player list mapped to staff DTOs. */
    public List<StaffPlayerDTO> getPlayers() {
        return staffMapper.toStaffPlayerDTOList(playerRepository.findAll());
    }

    /** Read-only team list mapped to staff DTOs. */
    public List<StaffTeamDTO> getTeams() {
        return staffMapper.toStaffTeamDTOList(teamRepository.findAll());
    }

    /** Read-only game list mapped to staff DTOs. */
    public List<StaffGameDTO> getGames() {
        return staffMapper.toStaffGameDTOList(gameRepository.findAll());
    }

    /** Verify a player by ID — sets isVerified to true. */
    @Transactional
    public void verifyPlayer(Long playerId) {
        var player = playerRepository.findById(playerId)
                .orElseThrow(() -> new RuntimeException("Player not found"));
        player.setIsVerified(true);
        playerRepository.save(player);
    }

    /** All coach applications mapped to staff DTOs. */
    public List<StaffCoachAppDTO> getCoachApplications() {
        return staffMapper.toStaffCoachAppDTOList(coachApplicationRepository.findAll());
    }

    /** Latest 10 user registrations mapped to staff DTOs. */
    public List<StaffRecentUserDTO> getRecentActivity() {
        return staffMapper.toStaffRecentUserDTOList(userRepository.findTop10ByOrderByCreatedAtDesc());
    }
}
