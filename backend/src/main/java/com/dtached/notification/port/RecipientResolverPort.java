package com.dtached.notification.port;

import com.dtached.auth.domain.entity.User;

import java.util.List;
import java.util.Map;

/**
 * Notification-owned port for resolving the recipient list of an admin
 * bulk or custom email.
 *
 * <p><strong>Scope.</strong> Exists so {@code AdminEmailService} can
 * translate an email-type tag (e.g. {@code "incomplete-profiles"}) or a
 * recipient-group tag (e.g. {@code "all-coaches"}) into a concrete
 * recipient list without importing
 * {@code notification.application.service.RecipientResolverService}
 * directly.</p>
 *
 * <p><strong>Return types.</strong> The resolver sits at the
 * intersection of auth ({@code User}), player, team, and event data.
 * User entities are auth-owned, not notification-owned, so returning a
 * {@link User} list here does <em>not</em> leak a notification domain
 * entity — it just forwards a cross-cutting read the caller can already
 * perform directly. The per-type {@code resolve} method returns a flat
 * {@code Map<String, Object>} shape carrying {@code userId},
 * {@code email}, {@code name}, plus occasional per-type extras
 * ({@code teamName}, {@code eventName}, {@code deadline}), mirroring
 * the existing contract.</p>
 *
 * <p><strong>Enforcement.</strong> The
 * {@code com.dtached.architecture.NotificationAclTest} ArchUnit rule
 * bans cross-domain imports of
 * {@code notification.application.service..}. Callers must reach
 * recipient resolution through this port.</p>
 */
public interface RecipientResolverPort {

    /**
     * Dispatches on a bulk-email type tag and returns the resolved
     * recipient list. Each map contains at minimum {@code userId},
     * {@code email}, and {@code name}, plus per-type extras where
     * relevant.
     *
     * <p>Supported types: {@code "incomplete-profiles"},
     * {@code "coaches-no-players"}, {@code "free-agents"},
     * {@code "event-deadline"}, {@code "payment-reminder"}.</p>
     */
    List<Map<String, Object>> resolve(String type);

    /**
     * Resolves the list of {@link User} recipients for the custom-email
     * endpoint.
     *
     * @param recipientGroup {@code "all-players"}, {@code "all-coaches"},
     *                       or {@code "specific"}
     * @param specificUserIds required when {@code recipientGroup} is
     *                        {@code "specific"}
     */
    List<User> resolveCustomRecipientUsers(String recipientGroup, List<Long> specificUserIds);

    /** Looks up a single user by id; throws when absent. */
    User resolveUserById(Long userId);

    /** Looks up a user by email; throws when absent. */
    User resolveUserByEmail(String email);
}
