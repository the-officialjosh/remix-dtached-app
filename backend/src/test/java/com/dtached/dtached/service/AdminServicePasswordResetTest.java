package com.dtached.dtached.service;

import com.dtached.dtached.model.User;
import com.dtached.dtached.model.enums.UserRole;
import com.dtached.dtached.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminServicePasswordResetTest {

    @Mock private UserRepository userRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private AuditService auditService;

    @InjectMocks private AdminService adminService;

    private User testUser;

    @BeforeEach
    void setUp() {
        testUser = User.builder()
                .id(1L)
                .email("player@test.com")
                .passwordHash("old-hash")
                .firstName("Test")
                .lastName("User")
                .role(UserRole.PLAYER)
                .isActive(true)
                .mustResetPassword(false)
                .build();
    }

    // ─── Happy Paths ───

    @Test
    void adminResetUserPassword_shouldEncodeAndSaveNewPassword() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(testUser));
        when(passwordEncoder.encode("TempPass123")).thenReturn("encoded-temp");
        when(userRepository.save(any(User.class))).thenReturn(testUser);

        adminService.adminResetUserPassword(1L, "TempPass123");

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());

        User saved = captor.getValue();
        assertEquals("encoded-temp", saved.getPasswordHash());
        assertTrue(saved.getMustResetPassword());
    }

    @Test
    void adminResetUserPassword_shouldSetMustResetPasswordFlag() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(testUser));
        when(passwordEncoder.encode(anyString())).thenReturn("encoded");
        when(userRepository.save(any(User.class))).thenReturn(testUser);

        assertFalse(testUser.getMustResetPassword());
        adminService.adminResetUserPassword(1L, "LongEnough1");
        assertTrue(testUser.getMustResetPassword());
    }

    // ─── Validation ───

    @Test
    void adminResetUserPassword_shouldRejectPasswordShorterThan8Chars() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(testUser));

        assertThrows(IllegalArgumentException.class,
                () -> adminService.adminResetUserPassword(1L, "short"));

        verify(userRepository, never()).save(any());
    }

    @Test
    void adminResetUserPassword_shouldRejectNullPassword() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(testUser));

        assertThrows(IllegalArgumentException.class,
                () -> adminService.adminResetUserPassword(1L, null));

        verify(userRepository, never()).save(any());
    }

    @Test
    void adminResetUserPassword_shouldThrowForNonExistentUser() {
        when(userRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(RuntimeException.class,
                () -> adminService.adminResetUserPassword(999L, "ValidPass1"));
    }
}
