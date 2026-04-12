package com.dtached.dtached.controller;

import com.dtached.dtached.repository.NotificationRepository;
import com.dtached.dtached.repository.UserRepository;
import com.dtached.dtached.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;
    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;

    private Long getUserId(Authentication auth) {
        String email = auth.getName();
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"))
                .getId();
    }

    @GetMapping
    public ResponseEntity<?> getNotifications(Authentication auth) {
        return ResponseEntity.ok(notificationService.getNotifications(getUserId(auth)));
    }

    @GetMapping("/unread-count")
    public ResponseEntity<?> getUnreadCount(Authentication auth) {
        return ResponseEntity.ok(Map.of("count", notificationService.getUnreadCount(getUserId(auth))));
    }

    @PutMapping("/{id}/read")
    public ResponseEntity<?> markRead(@PathVariable Long id, Authentication auth) {
        notificationService.markRead(id, getUserId(auth));
        return ResponseEntity.ok(Map.of("message", "Marked as read"));
    }

    @PutMapping("/read-all")
    public ResponseEntity<?> markAllRead(Authentication auth) {
        notificationService.markAllRead(getUserId(auth));
        return ResponseEntity.ok(Map.of("message", "All marked as read"));
    }

    @DeleteMapping("/{id}")
    @Transactional
    public ResponseEntity<?> deleteNotification(@PathVariable Long id, Authentication auth) {
        Long userId = getUserId(auth);
        notificationRepository.deleteByUserIdAndId(userId, id);
        return ResponseEntity.ok(Map.of("message", "Notification deleted"));
    }

    @DeleteMapping("/clear")
    @Transactional
    public ResponseEntity<?> clearNotifications(Authentication auth) {
        Long userId = getUserId(auth);
        notificationRepository.deleteByUserId(userId);
        return ResponseEntity.ok(Map.of("message", "All notifications cleared"));
    }
}
