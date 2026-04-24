package com.dtached.auth.infrastructure.security;

import com.dtached.auth.domain.entity.User;
import com.dtached.shared.domain.enums.UserRole;
import com.dtached.auth.infrastructure.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import com.dtached.auth.infrastructure.security.CustomUserDetailsService;

@ExtendWith(MockitoExtension.class)
class CustomUserDetailsServiceTest {

    @Mock private UserRepository userRepository;

    @InjectMocks private CustomUserDetailsService service;

    private User buildUser(String email, UserRole role, boolean active) {
        return User.builder()
                .email(email)
                .passwordHash("$2a$hashed")
                .role(role)
                .isActive(active)
                .build();
    }

    // ─── Successful load ───

    @Test
    void loadUserByUsername_shouldReturnUserDetailsWithRole() {
        User user = buildUser("admin@test.com", UserRole.ADMIN, true);
        when(userRepository.findByEmail("admin@test.com")).thenReturn(Optional.of(user));

        UserDetails details = service.loadUserByUsername("admin@test.com");

        assertEquals("admin@test.com", details.getUsername());
        assertTrue(details.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN")));
        assertTrue(details.isEnabled());
    }

    @Test
    void loadUserByUsername_shouldReturnPlayerRole() {
        User user = buildUser("player@test.com", UserRole.PLAYER, true);
        when(userRepository.findByEmail("player@test.com")).thenReturn(Optional.of(user));

        UserDetails details = service.loadUserByUsername("player@test.com");

        assertTrue(details.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_PLAYER")));
    }

    @Test
    void loadUserByUsername_shouldReturnCoachRole() {
        User user = buildUser("coach@test.com", UserRole.COACH, true);
        when(userRepository.findByEmail("coach@test.com")).thenReturn(Optional.of(user));

        UserDetails details = service.loadUserByUsername("coach@test.com");

        assertTrue(details.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_COACH")));
    }

    @Test
    void loadUserByUsername_shouldReturnStaffRole() {
        User user = buildUser("staff@test.com", UserRole.STAFF, true);
        when(userRepository.findByEmail("staff@test.com")).thenReturn(Optional.of(user));

        UserDetails details = service.loadUserByUsername("staff@test.com");

        assertTrue(details.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_STAFF")));
    }

    // TEAM_MANAGER folded into COACH by V85 (#838); endpoint guards now use COACH only.
    @Test
    @SuppressWarnings("deprecation")
    void loadUserByUsername_shouldReturnCoachRoleForLegacyTeamManager() {
        User user = buildUser("tm@test.com", UserRole.COACH, true);
        when(userRepository.findByEmail("tm@test.com")).thenReturn(Optional.of(user));

        UserDetails details = service.loadUserByUsername("tm@test.com");

        assertTrue(details.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_COACH")));
    }

    // ─── Null role (user hasn't selected yet) ───

    @Test
    void loadUserByUsername_shouldReturnEmptyAuthoritiesForNullRole() {
        User user = buildUser("new@test.com", null, true);
        when(userRepository.findByEmail("new@test.com")).thenReturn(Optional.of(user));

        UserDetails details = service.loadUserByUsername("new@test.com");

        assertTrue(details.getAuthorities().isEmpty());
    }

    // ─── Inactive user ───

    @Test
    void loadUserByUsername_shouldReturnDisabledForInactiveUser() {
        User user = buildUser("banned@test.com", UserRole.PLAYER, false);
        when(userRepository.findByEmail("banned@test.com")).thenReturn(Optional.of(user));

        UserDetails details = service.loadUserByUsername("banned@test.com");

        assertFalse(details.isEnabled());
    }

    // ─── User not found ───

    @Test
    void loadUserByUsername_shouldThrowForNonExistentUser() {
        when(userRepository.findByEmail("nobody@test.com")).thenReturn(Optional.empty());

        assertThrows(UsernameNotFoundException.class,
                () -> service.loadUserByUsername("nobody@test.com"));
    }

    // ─── Password is passed through ───

    @Test
    void loadUserByUsername_shouldContainPasswordHash() {
        User user = buildUser("user@test.com", UserRole.PLAYER, true);
        when(userRepository.findByEmail("user@test.com")).thenReturn(Optional.of(user));

        UserDetails details = service.loadUserByUsername("user@test.com");

        assertEquals("$2a$hashed", details.getPassword());
    }

    // ─── OAuth user with null password ───

    @Test
    void loadUserByUsername_shouldHandleNullPasswordForOAuthUser() {
        User user = User.builder()
                .id(42L)
                .email("oauth@test.com")
                .passwordHash(null)
                .role(UserRole.PLAYER)
                .isActive(true)
                .build();
        when(userRepository.findByEmail("oauth@test.com")).thenReturn(Optional.of(user));

        UserDetails details = service.loadUserByUsername("oauth@test.com");

        assertNotNull(details.getPassword());
        assertEquals("{noop}OAUTH_NO_PASSWORD_42", details.getPassword());
        assertEquals("oauth@test.com", details.getUsername());
        assertTrue(details.isEnabled());
    }

    @Test
    void loadUserByUsername_shouldPreferRealPasswordOverOAuthPlaceholder() {
        User user = User.builder()
                .id(99L)
                .email("hybrid@test.com")
                .passwordHash("$2a$realHash")
                .role(UserRole.COACH)
                .isActive(true)
                .build();
        when(userRepository.findByEmail("hybrid@test.com")).thenReturn(Optional.of(user));

        UserDetails details = service.loadUserByUsername("hybrid@test.com");

        assertEquals("$2a$realHash", details.getPassword());
    }
}
