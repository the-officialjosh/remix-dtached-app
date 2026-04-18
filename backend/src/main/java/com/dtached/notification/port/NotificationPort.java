package com.dtached.notification.port;

/**
 * Notification-owned port for cross-domain callers that need to publish
 * in-app notifications without importing
 * {@code notification.application.service..} or
 * {@code notification.infrastructure.repository..} directly.
 *
 * <p><strong>Scope.</strong> This port covers <em>in-app</em> notification
 * delivery — the bell-icon inbox rows persisted in {@code notifications}.
 * Transactional email is handled by a sibling port, {@link EmailPort}.</p>
 *
 * <p><strong>Enforcement.</strong> The
 * {@code com.dtached.architecture.NotificationAclTest} ArchUnit rule bans
 * cross-domain imports of {@code notification.application..} and
 * {@code notification.infrastructure..}. If you need something beyond
 * {@link #send}, add a port method and implement it in the default
 * adapter — don't reach for {@code NotificationService} directly.</p>
 *
 * <p><strong>Design note.</strong> Keep this interface narrow. Listeners
 * inside {@code notification.application.listener..} remain the preferred
 * path for domain-event-driven notifications; this port only exists for
 * synchronous call sites that still want a direct API.</p>
 */
public interface NotificationPort {

    /**
     * Persist an in-app notification for a specific user.
     *
     * <p>If the user does not exist, the call is silently dropped —
     * mirroring {@code NotificationService.send}'s existing behaviour so
     * that a stale {@code userId} cannot break a synchronous flow.</p>
     *
     * @param userId  the recipient user id; a missing user is a no-op
     * @param type    notification type tag (e.g. {@code "SYSTEM"},
     *                {@code "COACH_APPROVED"}, {@code "REMINDER"})
     * @param title   short title shown in the inbox
     * @param message body text shown in the inbox
     * @param link    optional deep-link URL; may be {@code null}
     */
    void send(Long userId, String type, String title, String message, String link);
}
