package com.dtached.auth.application.service;

import com.dtached.auth.domain.exception.UserNotFoundException;
import com.dtached.auth.domain.entity.User;
import com.dtached.shared.domain.enums.UserRole;
import com.dtached.auth.infrastructure.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;
import com.dtached.auth.application.service.UserService;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock private UserRepository userRepository;
    @InjectMocks private UserService userService;

    @Test
    void findByEmail_returnsUserWhenPresent() {
        User user = User.builder()
                .id(1L).email("coach@test.com").role(UserRole.COACH)
                .firstName("John").lastName("Doe")
                .isActive(true).emailConfirmed(true)
                .build();
        when(userRepository.findByEmail("coach@test.com")).thenReturn(Optional.of(user));

        User result = userService.findByEmail("coach@test.com");

        assertSame(user, result);
    }

    @Test
    void findByEmail_throwsUserNotFoundExceptionWhenAbsent() {
        when(userRepository.findByEmail("ghost@test.com")).thenReturn(Optional.empty());

        UserNotFoundException ex = assertThrows(
                UserNotFoundException.class,
                () -> userService.findByEmail("ghost@test.com"));
        assertEquals("User not found: ghost@test.com", ex.getMessage());
    }
}
