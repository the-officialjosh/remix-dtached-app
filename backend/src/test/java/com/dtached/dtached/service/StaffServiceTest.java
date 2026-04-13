package com.dtached.dtached.service;

import com.dtached.dtached.model.Game;
import com.dtached.dtached.model.User;
import com.dtached.dtached.dto.MediaDTO;
import com.dtached.dtached.mapper.MediaMapper;
import com.dtached.dtached.model.Media;
import com.dtached.dtached.model.Player;
import com.dtached.dtached.model.Team;
import com.dtached.dtached.repository.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StaffServiceTest {

    @Mock private EventRepository eventRepository;
    @Mock private GameRepository gameRepository;
    @Mock private MediaRepository mediaRepository;
    @Mock private PlayerRepository playerRepository;
    @Mock private TeamRepository teamRepository;
    @Mock private UserRepository userRepository;
    @Mock private MediaMapper mediaMapper;
    @InjectMocks private StaffService staffService;

    // ─── updateLivestream() ───

    @Test
    void updateLivestream_shouldUpdateStreamUrl() {
        Game game = new Game();
        when(gameRepository.findById(1L)).thenReturn(Optional.of(game));

        staffService.updateLivestream(1L, Map.of("streamUrl", "https://twitch.tv/game"));

        assertEquals("https://twitch.tv/game", game.getStreamUrl());
        verify(gameRepository).save(game);
    }

    @Test
    void updateLivestream_shouldUpdateScores() {
        Game game = new Game();
        when(gameRepository.findById(1L)).thenReturn(Optional.of(game));

        staffService.updateLivestream(1L, Map.of(
                "homeScore", 21,
                "awayScore", 14,
                "status", "IN_PROGRESS"
        ));

        assertEquals(21, game.getHomeScore());
        assertEquals(14, game.getAwayScore());
        assertEquals("IN_PROGRESS", game.getStatus());
    }

    @Test
    void updateLivestream_shouldUpdateFieldPosition() {
        Game game = new Game();
        when(gameRepository.findById(1L)).thenReturn(Optional.of(game));

        staffService.updateLivestream(1L, Map.of(
                "currentDown", 3,
                "distance", "8",
                "yardLine", "OPP 35"
        ));

        assertEquals(3, game.getCurrentDown());
        assertEquals("8", game.getDistance());
        assertEquals("OPP 35", game.getYardLine());
    }

    @Test
    void updateLivestream_shouldThrowForNonExistentGame() {
        when(gameRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(RuntimeException.class,
                () -> staffService.updateLivestream(999L, Map.of()));
    }

    @Test
    void updateLivestream_shouldHandlePartialUpdate() {
        Game game = new Game();
        game.setStreamUrl("old-url");
        game.setHomeScore(7);
        when(gameRepository.findById(1L)).thenReturn(Optional.of(game));

        staffService.updateLivestream(1L, Map.of("awayScore", 3));

        assertEquals("old-url", game.getStreamUrl()); // unchanged
        assertEquals(7, game.getHomeScore()); // unchanged
        assertEquals(3, game.getAwayScore()); // updated
    }

    // ─── uploadMedia() ───

    @Test
    void uploadMedia_shouldSaveMediaWithPlayer() {
        User user = User.builder().id(1L).email("staff@test.com").build();
        Player player = Player.builder().id(10L).build();
        when(userRepository.findByEmail("staff@test.com")).thenReturn(Optional.of(user));
        when(playerRepository.findById(10L)).thenReturn(Optional.of(player));
        when(mediaRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(mediaMapper.toDTO(any())).thenReturn(MediaDTO.builder().url("url").build());

        MediaDTO result = staffService.uploadMedia("staff@test.com", Map.of(
                "url", "https://s3.com/photo.jpg",
                "type", "photo",
                "playerId", 10L
        ));

        assertNotNull(result);
        verify(mediaRepository).save(any());
    }

    @Test
    void uploadMedia_shouldSaveMediaWithTeam() {
        User user = User.builder().id(1L).email("staff@test.com").build();
        Team team = Team.builder().id(5L).build();
        when(userRepository.findByEmail("staff@test.com")).thenReturn(Optional.of(user));
        when(teamRepository.findById(5L)).thenReturn(Optional.of(team));
        when(mediaRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(mediaMapper.toDTO(any())).thenReturn(MediaDTO.builder().build());

        staffService.uploadMedia("staff@test.com", Map.of("url", "https://s3.com/vid.mp4", "teamId", 5L));

        verify(mediaRepository).save(any());
    }

    @Test
    void uploadMedia_shouldThrowForUnknownUser() {
        when(userRepository.findByEmail("nobody@test.com")).thenReturn(Optional.empty());

        assertThrows(RuntimeException.class,
                () -> staffService.uploadMedia("nobody@test.com", Map.of("url", "x")));
    }
}
