package com.dtached.auth.application.service;

import com.dtached.auth.infrastructure.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * Writes {@code users.last_active_at} for the authenticated user (#648).
 *
 * <p>Extracted out of {@link com.dtached.auth.infrastructure.jwt.LastActiveAtFilter}
 * so the {@link Transactional @Transactional} boundary is honoured: Spring
 * proxy-based interception only applies to external calls, so a filter cannot
 * self-invoke its own @Transactional method and expect the UPDATE to run inside
 * a transaction — required by Spring Data's {@code @Modifying} query.
 */
@Service
@RequiredArgsConstructor
public class LastActiveTracker {

    private final UserRepository userRepository;

    @Transactional
    public void touch(String email, LocalDateTime now) {
        userRepository.touchLastActiveAt(email, now);
    }
}
