package com.dtached.notification.application.service;

import com.dtached.notification.api.response.NotificationDTO;
import com.dtached.notification.infrastructure.mapper.NotificationMapper;
import com.dtached.notification.domain.entity.Notification;
import com.dtached.auth.domain.entity.User;
import com.dtached.notification.infrastructure.repository.NotificationRepository;
import com.dtached.auth.infrastructure.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock private NotificationRepository notificationRepository;
    @Mock private UserRepository userRepository;
    @Mock private NotificationMapper notificationMapper;
    @InjectMocks private NotificationService notificationService;

    private User buildUser(Long id, String email) {
        return User.builder().id(id).email(email).build();
    }

    private Notification buildNotification(Long id, String type, String title, boolean isRead) {
        return Notification.builder()
                .id(id).type(type).title(title).message("msg")
                .isRead(isRead).createdAt(LocalDateTime.now()).build();
    }

    // ─── send() ───

    @Test
    void send_shouldSaveNotification() {
        User user = buildUser(1L, "a@b.com");
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(notificationRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        notificationService.send(1L, "TEAM_REQUEST", "New request", "Details", "/link");

        ArgumentCaptor<Notification> cap = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).save(cap.capture());
        assertEquals("TEAM_REQUEST", cap.getValue().getType());
        assertEquals("New request", cap.getValue().getTitle());
        assertFalse(cap.getValue().getIsRead());
    }

    @Test
    void send_shouldSkipWhenUserNotFound() {
        when(userRepository.findById(999L)).thenReturn(Optional.empty());

        notificationService.send(999L, "INFO", "Test", "msg", null);

        verify(notificationRepository, never()).save(any());
    }

    // ─── sendToEmail() ───

    @Test
    void sendToEmail_shouldSendWhenUserExists() {
        User user = buildUser(5L, "coach@test.com");
        when(userRepository.findByEmail("coach@test.com")).thenReturn(Optional.of(user));
        when(userRepository.findById(5L)).thenReturn(Optional.of(user));
        when(notificationRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        notificationService.sendToEmail("coach@test.com", "ALERT", "Title", "Body", "/x");

        verify(notificationRepository).save(any());
    }

    @Test
    void sendToEmail_shouldSkipWhenEmailNotFound() {
        when(userRepository.findByEmail("unknown@test.com")).thenReturn(Optional.empty());

        notificationService.sendToEmail("unknown@test.com", "A", "B", "C", null);

        verify(notificationRepository, never()).save(any());
    }

    // ─── getNotifications() ───

    @Test
    void getNotifications_shouldReturnMapped() {
        Notification n = buildNotification(1L, "INFO", "Welcome", false);
        List<Notification> notifications = List.of(n);
        NotificationDTO dto = NotificationDTO.builder().id(1L).type("INFO").title("Welcome").isRead(false).build();
        when(notificationRepository.findByUserIdOrderByCreatedAtDesc(1L)).thenReturn(notifications);
        when(notificationMapper.toDTOList(notifications)).thenReturn(List.of(dto));

        List<NotificationDTO> result = notificationService.getNotifications(1L);

        assertEquals(1, result.size());
        assertEquals("Welcome", result.get(0).getTitle());
        assertEquals(false, result.get(0).getIsRead());
    }

    @Test
    void getNotifications_shouldLimitTo50() {
        List<Notification> big = new java.util.ArrayList<>();
        for (int i = 0; i < 60; i++) {
            big.add(buildNotification((long) i, "INFO", "N" + i, false));
        }
        when(notificationRepository.findByUserIdOrderByCreatedAtDesc(1L)).thenReturn(big);
        List<Notification> subList = big.subList(0, 50);
        List<NotificationDTO> fiftyDTOs = new java.util.ArrayList<>();
        for (int i = 0; i < 50; i++) {
            fiftyDTOs.add(NotificationDTO.builder().id((long) i).build());
        }
        when(notificationMapper.toDTOList(subList)).thenReturn(fiftyDTOs);

        List<NotificationDTO> result = notificationService.getNotifications(1L);

        assertEquals(50, result.size());
    }

    // ─── getUnreadCount() ───

    @Test
    void getUnreadCount_shouldReturn() {
        when(notificationRepository.countByUserIdAndIsReadFalse(1L)).thenReturn(5L);

        assertEquals(5L, notificationService.getUnreadCount(1L));
    }

    // ─── markRead() ───

    @Test
    void markRead_shouldMarkSingleNotification() {
        User user = buildUser(1L, "a@b.com");
        Notification n = buildNotification(10L, "INFO", "Title", false);
        n.setUser(user);
        when(notificationRepository.findById(10L)).thenReturn(Optional.of(n));

        notificationService.markRead(10L, 1L);

        assertTrue(n.getIsRead());
        verify(notificationRepository).save(n);
    }

    @Test
    void markRead_shouldNotMarkIfWrongUser() {
        User user = buildUser(2L, "other@b.com");
        Notification n = buildNotification(10L, "INFO", "Title", false);
        n.setUser(user);
        when(notificationRepository.findById(10L)).thenReturn(Optional.of(n));

        notificationService.markRead(10L, 1L); // userId 1 ≠ 2

        assertFalse(n.getIsRead());
        verify(notificationRepository, never()).save(any());
    }

    // ─── markAllRead() ───

    @Test
    void markAllRead_shouldMarkAllUnread() {
        User user = buildUser(1L, "a@b.com");
        Notification n1 = buildNotification(1L, "A", "A", false);
        Notification n2 = buildNotification(2L, "B", "B", false);
        when(notificationRepository.findByUserIdAndIsReadFalseOrderByCreatedAtDesc(1L))
                .thenReturn(List.of(n1, n2));

        notificationService.markAllRead(1L);

        assertTrue(n1.getIsRead());
        assertTrue(n2.getIsRead());
        verify(notificationRepository, times(2)).save(any());
    }

    // ─── getUserIdByEmail() ───

    @Test
    void getUserIdByEmail_shouldReturnUserId() {
        User user = buildUser(7L, "test@test.com");
        when(userRepository.findByEmail("test@test.com")).thenReturn(Optional.of(user));

        assertEquals(7L, notificationService.getUserIdByEmail("test@test.com"));
    }

    @Test
    void getUserIdByEmail_shouldThrowWhenNotFound() {
        when(userRepository.findByEmail("ghost@test.com")).thenReturn(Optional.empty());

        assertThrows(RuntimeException.class,
                () -> notificationService.getUserIdByEmail("ghost@test.com"));
    }

    // ─── deleteNotification() ───

    @Test
    void deleteNotification_shouldSoftDeleteViaRepository() {
        notificationService.deleteNotification(1L, 42L);

        verify(notificationRepository)
                .softDeleteByUserIdAndId(eq(1L), eq(42L), any(LocalDateTime.class));
        // Hard-delete methods no longer exist on the repository (#237) — any
        // call would fail at compile time, so we only assert the soft-delete
        // invocation above.
    }

    // ─── clearNotifications() ───

    @Test
    void clearNotifications_shouldSoftDeleteAllForUser() {
        notificationService.clearNotifications(1L);

        verify(notificationRepository)
                .softDeleteByUserId(eq(1L), any(LocalDateTime.class));
    }
}
