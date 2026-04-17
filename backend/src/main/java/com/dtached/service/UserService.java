package com.dtached.service;

import com.dtached.exception.UserNotFoundException;
import com.dtached.model.User;
import com.dtached.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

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

    /** Total user count — used by dashboard aggregations. */
    @Transactional(readOnly = true)
    public long countAll() {
        return userRepository.count();
    }

    /**
     * Returns the 10 most recently registered users, newest first.
     * Callers (e.g. StaffService, AdminDashboardService) are responsible for
     * projecting to their own activity feed DTO shape.
     */
    @Transactional(readOnly = true)
    public List<User> findRecentRegistrations() {
        return userRepository.findTop10ByOrderByCreatedAtDesc();
    }
}
