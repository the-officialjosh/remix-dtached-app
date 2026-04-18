package com.dtached.service;

import com.dtached.notification.application.service.EmailService;

import com.dtached.auth.domain.entity.LoginSession;
import com.dtached.auth.domain.entity.User;
import com.dtached.auth.infrastructure.repository.LoginSessionRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import com.dtached.auth.application.service.LoginTrackingService;

@ExtendWith(MockitoExtension.class)
class LoginTrackingServiceTest {

    @Mock private LoginSessionRepository loginSessionRepository;
    @Mock private EmailService emailService;
    @InjectMocks private LoginTrackingService service;

    // ─── trackLogin ───

    @Test
    void trackLogin_shouldSaveSession() {
        User user = User.builder().id(1L).email("test@test.com").build();
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getHeader("X-Forwarded-For")).thenReturn(null);
        when(request.getRemoteAddr()).thenReturn("192.168.1.1");
        when(request.getHeader("User-Agent")).thenReturn("Mozilla/5.0 (Windows NT 10.0) Chrome/120");
        when(loginSessionRepository.existsByUserAndIpAddress(user, "192.168.1.1")).thenReturn(false);

        service.trackLogin(user, request);

        ArgumentCaptor<LoginSession> captor = ArgumentCaptor.forClass(LoginSession.class);
        verify(loginSessionRepository).save(captor.capture());
        assertEquals("192.168.1.1", captor.getValue().getIpAddress());
        assertEquals("Chrome on Windows", captor.getValue().getDeviceLabel());
    }

    @Test
    void trackLogin_shouldExtractIpFromForwardedHeader() {
        User user = User.builder().id(1L).email("test@test.com").build();
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getHeader("X-Forwarded-For")).thenReturn("10.0.0.1, 192.168.1.1");
        when(request.getHeader("User-Agent")).thenReturn("Safari/605.1.15");
        when(loginSessionRepository.existsByUserAndIpAddress(user, "10.0.0.1")).thenReturn(true);

        service.trackLogin(user, request);

        ArgumentCaptor<LoginSession> captor = ArgumentCaptor.forClass(LoginSession.class);
        verify(loginSessionRepository).save(captor.capture());
        assertEquals("10.0.0.1", captor.getValue().getIpAddress());
    }

    @Test
    void trackLogin_shouldDetectMacOSSafari() {
        User user = User.builder().id(1L).email("test@test.com").build();
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getHeader("X-Forwarded-For")).thenReturn(null);
        when(request.getRemoteAddr()).thenReturn("1.2.3.4");
        when(request.getHeader("User-Agent")).thenReturn("Mozilla/5.0 (Macintosh; Intel Mac OS X) Safari/605.1");
        when(loginSessionRepository.existsByUserAndIpAddress(user, "1.2.3.4")).thenReturn(true);

        service.trackLogin(user, request);

        ArgumentCaptor<LoginSession> captor = ArgumentCaptor.forClass(LoginSession.class);
        verify(loginSessionRepository).save(captor.capture());
        assertEquals("Safari on macOS", captor.getValue().getDeviceLabel());
    }

    @Test
    void trackLogin_shouldDetectFirefoxOnLinux() {
        User user = User.builder().id(1L).email("test@test.com").build();
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getHeader("X-Forwarded-For")).thenReturn(null);
        when(request.getRemoteAddr()).thenReturn("5.5.5.5");
        when(request.getHeader("User-Agent")).thenReturn("Mozilla/5.0 (X11; Linux x86_64; rv:109.0) Firefox/119.0");
        when(loginSessionRepository.existsByUserAndIpAddress(user, "5.5.5.5")).thenReturn(true);

        service.trackLogin(user, request);

        ArgumentCaptor<LoginSession> captor = ArgumentCaptor.forClass(LoginSession.class);
        verify(loginSessionRepository).save(captor.capture());
        assertEquals("Firefox on Linux", captor.getValue().getDeviceLabel());
    }

    // ─── getRecentSessions ───

    @Test
    void getRecentSessions_shouldDelegate() {
        User user = User.builder().id(1L).build();
        LoginSession session = LoginSession.builder().id(1L).build();
        when(loginSessionRepository.findTop10ByUserOrderByCreatedAtDesc(user)).thenReturn(List.of(session));

        List<LoginSession> result = service.getRecentSessions(user);

        assertEquals(1, result.size());
    }
}
