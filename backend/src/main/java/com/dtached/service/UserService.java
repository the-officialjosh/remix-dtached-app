package com.dtached.service;

import com.dtached.exception.UserNotFoundException;
import com.dtached.model.User;
import com.dtached.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Shared user lookup service. Centralizes the {@code findByEmail} pattern
 * that was previously duplicated across services and controllers, and ensures
 * a 404 (not 500) response when the user is missing — see
 * {@link com.dtached.config.GlobalExceptionHandler}.
 */
@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public User findByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new UserNotFoundException("User not found: " + email));
    }
}
