package com.dtached.player.application.service;

import com.dtached.auth.application.service.UserService;
import com.dtached.auth.domain.entity.User;
import com.dtached.player.domain.entity.Player;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Pins the behaviour of {@link PlayerVerificationService} — extracted from
 * {@link PlayerService} in W6 (issue #681). Mirrors the verification
 * scenarios previously covered by {@code PlayerServiceCharacterizationTest},
 * now asserted directly against the split-out service so the facade
 * forwarding is decoupled from the lookup semantics.
 */
@ExtendWith(MockitoExtension.class)
class PlayerVerificationServiceTest {

    @Mock private PlayerRepository playerRepository;
    @Mock private UserService userService;

    @InjectMocks private PlayerVerificationService playerVerificationService;

    @Test
    void verifyPlayer_adminPath_loadsById_setsVerifiedAndSaves() {
        User admin = User.builder().id(999L).email("admin@x.com").build();
        Player target = Player.builder().id(42L).isVerified(false).build();

        when(userService.findByEmail("admin@x.com")).thenReturn(admin);
        when(playerRepository.findById(42L)).thenReturn(Optional.of(target));

        playerVerificationService.verifyPlayer("admin@x.com", 42L);

        assertTrue(target.getIsVerified());
        verify(playerRepository).save(target);
        verify(playerRepository, never()).findFirstByUserId(anyLong());
    }

    @Test
    void verifyPlayer_selfPath_loadsByUserId_setsVerifiedAndSaves() {
        User user = User.builder().id(1L).email("p@test.com").build();
        Player me = Player.builder().id(10L).user(user).isVerified(false).build();

        when(userService.findByEmail("p@test.com")).thenReturn(user);
        when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.of(me));

        playerVerificationService.verifyPlayer("p@test.com", null);

        assertTrue(me.getIsVerified());
        verify(playerRepository).save(me);
        verify(playerRepository, never()).findById(anyLong());
    }

    @Test
    void verifyPlayer_missingAdminTarget_throws_noSave() {
        User admin = User.builder().id(999L).email("admin@x.com").build();
        when(userService.findByEmail("admin@x.com")).thenReturn(admin);
        when(playerRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(RuntimeException.class,
                () -> playerVerificationService.verifyPlayer("admin@x.com", 999L));
        verify(playerRepository, never()).save(any());
    }

    @Test
    void verifyPlayer_missingSelfTarget_throws_noSave() {
        User user = User.builder().id(1L).email("p@test.com").build();
        when(userService.findByEmail("p@test.com")).thenReturn(user);
        when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.empty());

        assertThrows(RuntimeException.class,
                () -> playerVerificationService.verifyPlayer("p@test.com", null));
        verify(playerRepository, never()).save(any());
    }

    @Test
    void verifyPlayerById_setsVerifiedAndSaves() {
        Player target = Player.builder().id(55L).isVerified(false).build();
        when(playerRepository.findById(55L)).thenReturn(Optional.of(target));

        playerVerificationService.verifyPlayerById(55L);

        assertTrue(target.getIsVerified());
        verify(playerRepository).save(target);
    }

    @Test
    void verifyPlayerById_missing_throws_noSave() {
        when(playerRepository.findById(404L)).thenReturn(Optional.empty());

        assertThrows(RuntimeException.class,
                () -> playerVerificationService.verifyPlayerById(404L));
        verify(playerRepository, never()).save(any());
    }
}
