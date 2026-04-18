package com.dtached.notification.application.service;

import com.dtached.notification.api.response.NotificationDTO;
import com.dtached.auth.domain.exception.UserNotFoundException;
import com.dtached.notification.infrastructure.mapper.NotificationMapper;
import com.dtached.notification.domain.entity.Notification;
import com.dtached.auth.domain.entity.User;
import com.dtached.notification.infrastructure.repository.NotificationRepository;
import com.dtached.auth.infrastructure.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final NotificationMapper notificationMapper;

    /** Send a notification to a specific user */
    public void send(Long userId, String type, String title, String message, String link) {
        User user = userRepository.findById(userId).orElse(null);
        if (user == null) return;

        notificationRepository.save(Notification.builder()
                .user(user)
                .type(type)
                .title(title)
                .message(message)
                .link(link)
                .isRead(false)
                .createdAt(LocalDateTime.now())
                .build());

        log.info("🔔 NOTIFICATION: [{}] {} → user={}", type, title, userId);
    }

    /** Send to a specific user by email */
    public void sendToEmail(String email, String type, String title, String message, String link) {
        userRepository.findByEmail(email).ifPresent(u ->
                send(u.getId(), type, title, message, link));
    }

    /** Get all notifications for a user (latest 50) */
    public List<NotificationDTO> getNotifications(Long userId) {
        List<Notification> notifications = notificationRepository.findByUserIdOrderByCreatedAtDesc(userId);
        return notificationMapper.toDTOList(
                notifications.size() > 50 ? notifications.subList(0, 50) : notifications
        );
    }

    /** Get unread count */
    public long getUnreadCount(Long userId) {
        return notificationRepository.countByUserIdAndIsReadFalse(userId);
    }

    /** Mark a single notification as read */
    @Transactional
    public void markRead(Long notificationId, Long userId) {
        notificationRepository.findById(notificationId).ifPresent(n -> {
            if (n.getUser().getId().equals(userId)) {
                n.setIsRead(true);
                notificationRepository.save(n);
            }
        });
    }

    /** Mark all as read */
    @Transactional
    public void markAllRead(Long userId) {
        notificationRepository.findByUserIdAndIsReadFalseOrderByCreatedAtDesc(userId)
                .forEach(n -> {
                    n.setIsRead(true);
                    notificationRepository.save(n);
                });
    }

    /**
     * Resolves an authenticated principal email to the user's ID.
     * Used by NotificationController to avoid direct repository calls (#270).
     */
    public Long getUserIdByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new UserNotFoundException("User not found"))
                .getId();
    }

    /**
     * Dismiss a single notification, scoped to the owning user.
     *
     * <p>Soft-deletes the row (sets {@code deleted_at = now()}) so it disappears
     * from default reads via the entity's {@code @SQLRestriction} but remains
     * physically present for audit (#237). Replaces the earlier hard-delete
     * behavior that violated the project's soft-delete convention.
     */
    @Transactional
    public void deleteNotification(Long userId, Long notificationId) {
        notificationRepository.softDeleteByUserIdAndId(
                userId, notificationId, LocalDateTime.now());
    }

    /**
     * Dismiss all notifications for a user.
     *
     * <p>Soft-deletes every row owned by the user so they disappear from default
     * reads while remaining queryable via native SQL for audit (#237).
     */
    @Transactional
    public void clearNotifications(Long userId) {
        notificationRepository.softDeleteByUserId(userId, LocalDateTime.now());
    }
}

