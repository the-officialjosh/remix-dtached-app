package com.dtached.dtached.service;

import com.dtached.dtached.dto.NotificationDTO;
import com.dtached.dtached.mapper.NotificationMapper;
import com.dtached.dtached.model.Notification;
import com.dtached.dtached.model.User;
import com.dtached.dtached.repository.NotificationRepository;
import com.dtached.dtached.repository.UserRepository;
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
}

