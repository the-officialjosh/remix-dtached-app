package com.dtached.dtached.service;

import com.dtached.dtached.dto.UpdateProfileRequest;
import com.dtached.dtached.dto.UserProfileDTO;
import com.dtached.dtached.model.Player;
import com.dtached.dtached.model.Team;
import com.dtached.dtached.model.User;
import com.dtached.dtached.model.enums.UserRole;
import com.dtached.dtached.repository.PlayerRepository;
import com.dtached.dtached.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProfileServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private PlayerRepository playerRepository;
    @Mock private StorageService storageService;
    @InjectMocks private ProfileService profileService;

    private User buildUser(Long id, String email, UserRole role) {
        return User.builder()
                .id(id).email(email).role(role)
                .firstName("John").lastName("Doe")
                .isActive(true).emailConfirmed(true)
                .build();
    }

    // ─── getProfile() ───

    @Test
    void getProfile_shouldReturnBasicProfile() {
        User user = buildUser(1L, "coach@test.com", UserRole.COACH);
        when(userRepository.findByEmail("coach@test.com")).thenReturn(Optional.of(user));
        when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.empty());

        UserProfileDTO result = profileService.getProfile("coach@test.com");

        assertEquals("coach@test.com", result.getEmail());
        assertEquals("COACH", result.getRole());
        assertEquals("John", result.getFirstName());
        assertFalse(result.getHasPlayerProfile());
    }

    @Test
    void getProfile_shouldIncludePlayerData() {
        User user = buildUser(1L, "player@test.com", UserRole.PLAYER);
        Team team = Team.builder().id(1L).name("Tigers").build();
        Player player = Player.builder()
                .id(10L).user(user).team(team)
                .position("QB").height("6'2\"").weight("200")
                .status("ON_TEAM").isVerified(true).firstName("John").lastName("Doe")
                .build();

        when(userRepository.findByEmail("player@test.com")).thenReturn(Optional.of(user));
        when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.of(player));

        UserProfileDTO result = profileService.getProfile("player@test.com");

        assertTrue(result.getHasPlayerProfile());
        assertEquals("QB", result.getPosition());
        assertEquals("Tigers", result.getTeamName());
        assertEquals(10L, result.getPlayerId());
    }

    @Test
    void getProfile_shouldThrowForUnknownUser() {
        when(userRepository.findByEmail("nobody@test.com")).thenReturn(Optional.empty());

        assertThrows(RuntimeException.class,
                () -> profileService.getProfile("nobody@test.com"));
    }

    @Test
    void getProfile_shouldHandleNullRole() {
        User user = buildUser(1L, "new@test.com", null);
        when(userRepository.findByEmail("new@test.com")).thenReturn(Optional.of(user));
        when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.empty());

        UserProfileDTO result = profileService.getProfile("new@test.com");

        assertNull(result.getRole());
    }

    // ─── updateProfile() ───

    @Test
    void updateProfile_shouldUpdateUserFields() {
        User user = buildUser(1L, "user@test.com", UserRole.COACH);
        when(userRepository.findByEmail("user@test.com")).thenReturn(Optional.of(user));
        when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.empty());

        UpdateProfileRequest req = new UpdateProfileRequest();
        req.setFirstName("Jane");
        req.setLastName("Smith");

        profileService.updateProfile("user@test.com", req);

        assertEquals("Jane", user.getFirstName());
        assertEquals("Smith", user.getLastName());
        verify(userRepository).save(user);
    }

    @Test
    void updateProfile_shouldUpdatePlayerFields() {
        User user = buildUser(1L, "player@test.com", UserRole.PLAYER);
        Player player = Player.builder()
                .id(10L).user(user).firstName("John").lastName("Doe")
                .status("FREE_AGENT").isVerified(false).build();

        when(userRepository.findByEmail("player@test.com")).thenReturn(Optional.of(user));
        when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.of(player));

        UpdateProfileRequest req = new UpdateProfileRequest();
        req.setPosition("WR");
        req.setHeight("5'11\"");
        req.setWeight("180");
        req.setCity("Montreal");

        profileService.updateProfile("player@test.com", req);

        assertEquals("WR", player.getPosition());
        assertEquals("5'11\"", player.getHeight());
        assertEquals("Montreal", player.getCity());
        verify(playerRepository).save(player);
    }

    @Test
    void updateProfile_shouldAutoCreatePlayerForPlayerRole() {
        User user = buildUser(1L, "newplayer@test.com", UserRole.PLAYER);
        when(userRepository.findByEmail("newplayer@test.com")).thenReturn(Optional.of(user));
        when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.empty());

        UpdateProfileRequest req = new UpdateProfileRequest();
        req.setPosition("RB");

        profileService.updateProfile("newplayer@test.com", req);

        verify(playerRepository).save(any(Player.class));
    }

    @Test
    void updateProfile_shouldDeleteOldPhotoFromBucket() {
        User user = buildUser(1L, "user@test.com", UserRole.PLAYER);
        user.setPhotoUrl("/api/files/photos/old-uuid.jpg");
        Player player = Player.builder()
                .id(10L).user(user).firstName("J").lastName("D")
                .status("FREE_AGENT").isVerified(false).build();

        when(userRepository.findByEmail("user@test.com")).thenReturn(Optional.of(user));
        when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.of(player));

        UpdateProfileRequest req = new UpdateProfileRequest();
        req.setPhotoUrl("/api/files/photos/new-uuid.jpg");

        profileService.updateProfile("user@test.com", req);

        verify(storageService).deleteFile("photos/old-uuid.jpg");
    }

    @Test
    void updateProfile_shouldUpdateNotificationPreferences() {
        User user = buildUser(1L, "user@test.com", UserRole.COACH);
        when(userRepository.findByEmail("user@test.com")).thenReturn(Optional.of(user));
        when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.empty());

        UpdateProfileRequest req = new UpdateProfileRequest();
        req.setNotifyTeamRequests(false);
        req.setNotifyMatchUpdates(true);
        req.setNotifyEventEligibility(true);
        req.setNotifyRosterLocks(false);

        profileService.updateProfile("user@test.com", req);

        assertFalse(user.getNotifyTeamRequests());
        assertTrue(user.getNotifyMatchUpdates());
        verify(userRepository).save(user);
    }
}
