package com.dtached.auth.application.service;

import com.dtached.auth.domain.exception.UserNotFoundException;
import com.dtached.auth.domain.entity.User;
import com.dtached.shared.domain.enums.UserRole;
import com.dtached.auth.infrastructure.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import com.dtached.auth.application.service.EncryptionService;
import com.dtached.auth.application.service.TotpService;
import com.dtached.auth.application.service.UserService;

@ExtendWith(MockitoExtension.class)
class TotpServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private UserService userService;
    @Mock private EncryptionService encryptionService;

    @InjectMocks private TotpService totpService;

    private User testUser;

    @BeforeEach
    void setUp() {
        // Make encryption passthrough for tests (lenient — not all tests hit these)
        lenient().when(encryptionService.encrypt(anyString())).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(encryptionService.decrypt(anyString())).thenAnswer(inv -> inv.getArgument(0));

        testUser = User.builder()
                .id(1L)
                .email("user@test.com")
                .firstName("Test")
                .lastName("User")
                .role(UserRole.PLAYER)
                .twoFactorEnabled(false)
                .build();
    }

    // ─── generateSecret ───

    @Test
    void generateSecret_shouldCreateSecretAndSaveUser() {
        when(userService.findByEmail("user@test.com")).thenReturn(testUser);
        when(userRepository.save(any(User.class))).thenReturn(testUser);

        TotpService.TotpSetupResponse response = totpService.generateSecret("user@test.com");

        assertNotNull(response);
        assertNotNull(response.secret());
        assertFalse(response.secret().isEmpty());
        // QR code can be null or a data URI
        verify(userRepository).save(any(User.class));
    }

    @Test
    void generateSecret_shouldStoreSecretOnUser() {
        when(userService.findByEmail("user@test.com")).thenReturn(testUser);
        when(userRepository.save(any(User.class))).thenReturn(testUser);

        totpService.generateSecret("user@test.com");

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertNotNull(captor.getValue().getTotpSecret());
    }

    @Test
    void generateSecret_shouldThrowForNonExistentUser() {
        when(userService.findByEmail("nobody@test.com"))
                .thenThrow(new UserNotFoundException("User not found: nobody@test.com"));

        assertThrows(UserNotFoundException.class, () -> totpService.generateSecret("nobody@test.com"));
    }

    // ─── verifyAndEnable ───

    @Test
    void verifyAndEnable_shouldThrowWhenNoSecretExists() {
        testUser.setTotpSecret(null);
        when(userService.findByEmail("user@test.com")).thenReturn(testUser);

        assertThrows(RuntimeException.class,
                () -> totpService.verifyAndEnable("user@test.com", "123456"));
    }

    @Test
    void verifyAndEnable_shouldRejectInvalidCode() {
        testUser.setTotpSecret("JBSWY3DPEHPK3PXP"); // valid base32 secret
        when(userService.findByEmail("user@test.com")).thenReturn(testUser);

        boolean result = totpService.verifyAndEnable("user@test.com", "000000");

        assertFalse(result);
        // Should NOT enable 2FA on invalid code
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void verifyAndEnable_shouldThrowForNonExistentUser() {
        when(userService.findByEmail("nobody@test.com"))
                .thenThrow(new UserNotFoundException("User not found: nobody@test.com"));

        assertThrows(UserNotFoundException.class,
                () -> totpService.verifyAndEnable("nobody@test.com", "123456"));
    }

    // ─── disable ───

    @Test
    void disable_shouldClearSecretAndDisable2fa() {
        testUser.setTotpSecret("secret123");
        testUser.setTwoFactorEnabled(true);
        when(userService.findByEmail("user@test.com")).thenReturn(testUser);
        when(userRepository.save(any(User.class))).thenReturn(testUser);

        totpService.disable("user@test.com");

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertNull(captor.getValue().getTotpSecret());
        assertFalse(captor.getValue().getTwoFactorEnabled());
    }

    @Test
    void disable_shouldThrowForNonExistentUser() {
        when(userService.findByEmail("nobody@test.com"))
                .thenThrow(new UserNotFoundException("User not found: nobody@test.com"));

        assertThrows(UserNotFoundException.class, () -> totpService.disable("nobody@test.com"));
    }

    // ─── is2faEnabled ───

    @Test
    void is2faEnabled_shouldReturnTrueWhenEnabled() {
        testUser.setTwoFactorEnabled(true);
        when(userRepository.findByEmail("user@test.com")).thenReturn(Optional.of(testUser));

        assertTrue(totpService.is2faEnabled("user@test.com"));
    }

    @Test
    void is2faEnabled_shouldReturnFalseWhenDisabled() {
        testUser.setTwoFactorEnabled(false);
        when(userRepository.findByEmail("user@test.com")).thenReturn(Optional.of(testUser));

        assertFalse(totpService.is2faEnabled("user@test.com"));
    }

    @Test
    void is2faEnabled_shouldReturnFalseForNonExistentUser() {
        when(userRepository.findByEmail("nobody@test.com")).thenReturn(Optional.empty());

        assertFalse(totpService.is2faEnabled("nobody@test.com"));
    }

    // ─── verifyLoginCode ───

    @Test
    void verifyLoginCode_shouldThrowForNonExistentUser() {
        when(userService.findByEmail("nobody@test.com"))
                .thenThrow(new UserNotFoundException("User not found: nobody@test.com"));

        assertThrows(UserNotFoundException.class,
                () -> totpService.verifyLoginCode("nobody@test.com", "123456"));
    }

    @Test
    void verifyLoginCode_shouldRejectInvalidCode() {
        testUser.setTotpSecret("JBSWY3DPEHPK3PXP");
        when(userService.findByEmail("user@test.com")).thenReturn(testUser);

        assertFalse(totpService.verifyLoginCode("user@test.com", "000000"));
    }
}
