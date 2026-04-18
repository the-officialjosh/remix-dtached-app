package com.dtached.auth.application.service;

import com.dtached.auth.domain.exception.UserNotFoundException;
import com.dtached.auth.domain.entity.User;
import com.dtached.shared.domain.enums.AccountType;
import com.dtached.auth.infrastructure.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import com.dtached.team.application.service.StaffService;

/**
 * Shared user lookup service. Centralizes the {@code findByEmail} pattern
 * that was previously duplicated across services and controllers, and ensures
 * a 404 (not 500) response when the user is missing — see
 * {@link com.dtached.config.GlobalExceptionHandler}.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class UserService {

    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public User findByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new UserNotFoundException("User not found: " + email));
    }

    /**
     * Find a user by ID. Throws if missing.
     * Centralizes the findById lookup pattern so split services can depend on
     * UserService instead of injecting UserRepository directly.
     */
    @Transactional(readOnly = true)
    public User findById(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException("User not found: " + userId));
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

    /**
     * Set account type on a user. Can only be set once — irreversible.
     * Moved from MembershipService (#529) — this is a user-domain operation.
     */
    @Transactional
    public void setAccountType(Long userId, AccountType accountType) {
        User user = findById(userId);
        if (user.getAccountType() != null) {
            throw new IllegalStateException("Account type is already set to " + user.getAccountType() + " and cannot be changed.");
        }
        user.setAccountType(accountType);
        userRepository.save(user);
        log.info("[ACCOUNT_TYPE] User {} set to {}", user.getEmail(), accountType);
    }
}
