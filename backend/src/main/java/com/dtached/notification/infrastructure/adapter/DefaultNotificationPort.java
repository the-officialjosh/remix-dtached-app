package com.dtached.notification.infrastructure.adapter;

import com.dtached.notification.application.service.NotificationService;
import com.dtached.notification.port.NotificationPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Default {@link NotificationPort} adapter, backed by the existing
 * {@link NotificationService}.
 *
 * <p>Lives on the notification side of the boundary so
 * {@code NotificationService} stays an implementation detail — external
 * consumers only ever see the port interface.</p>
 */
@Component
@RequiredArgsConstructor
class DefaultNotificationPort implements NotificationPort {

    private final NotificationService notificationService;

    @Override
    public void send(Long userId, String type, String title, String message, String link) {
        notificationService.send(userId, type, title, message, link);
    }
}
