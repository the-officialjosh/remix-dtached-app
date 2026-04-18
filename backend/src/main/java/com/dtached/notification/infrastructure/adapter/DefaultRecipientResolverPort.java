package com.dtached.notification.infrastructure.adapter;

import com.dtached.auth.domain.entity.User;
import com.dtached.notification.application.service.RecipientResolverService;
import com.dtached.notification.port.RecipientResolverPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * Default {@link RecipientResolverPort} adapter, backed by the existing
 * {@link RecipientResolverService}.
 *
 * <p>Thin pass-through that keeps the six underlying repositories
 * (player, user, team, team-staff, event-registration) hidden behind
 * the notification module boundary.</p>
 */
@Component
@RequiredArgsConstructor
class DefaultRecipientResolverPort implements RecipientResolverPort {

    private final RecipientResolverService recipientResolverService;

    @Override
    public List<Map<String, Object>> resolve(String type) {
        return recipientResolverService.resolve(type);
    }

    @Override
    public List<User> resolveCustomRecipientUsers(String recipientGroup, List<Long> specificUserIds) {
        return recipientResolverService.resolveCustomRecipientUsers(recipientGroup, specificUserIds);
    }

    @Override
    public User resolveUserById(Long userId) {
        return recipientResolverService.resolveUserById(userId);
    }

    @Override
    public User resolveUserByEmail(String email) {
        return recipientResolverService.resolveUserByEmail(email);
    }
}
