package com.dtached.auth.application.service;

import com.dtached.auth.application.facade.AuthContext;
import com.dtached.auth.application.facade.AuthMethod;
import com.dtached.auth.domain.entity.LoginSession;
import com.dtached.auth.domain.entity.User;
import com.dtached.auth.infrastructure.repository.LoginSessionRepository;
import com.dtached.notification.application.service.EmailService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class LoginTrackingService {

    private final LoginSessionRepository loginSessionRepository;
    private final EmailService emailService;

    @Value("${app.mail.enabled:false}")
    private boolean mailEnabled;

    /**
     * Track a login via the facade pipeline, using AuthContext as the sole
     * source of ip/ua. The auth method is recorded in logs but kept out of
     * the LoginSession entity until schema catches up.
     */
    @Transactional
    public void trackFacadeLogin(User user, AuthContext context, AuthMethod method) {
        String ip = context != null ? context.ipAddress() : null;
        String userAgent = context != null ? context.userAgent() : null;
        recordSession(user, ip, userAgent, method != null ? method.name() : null);
    }

    /**
     * Track a login — saves session info and optionally sends alert for new devices.
     */
    @Transactional
    public void trackLogin(User user, HttpServletRequest request) {
        String ip = extractIp(request);
        String userAgent = request.getHeader("User-Agent");
        recordSession(user, ip, userAgent, null);
    }

    private void recordSession(User user, String ip, String userAgent, String method) {
        String deviceLabel = parseDeviceLabel(userAgent);

        // Check if this is a new IP for this user
        boolean isNewDevice = !loginSessionRepository.existsByUserAndIpAddress(user, ip);

        // Save session
        LoginSession session = LoginSession.builder()
                .user(user)
                .ipAddress(ip)
                .userAgent(userAgent != null ? userAgent.substring(0, Math.min(userAgent.length(), 500)) : null)
                .deviceLabel(deviceLabel)
                .build();
        loginSessionRepository.save(session);

        // Alert on new device/IP
        if (isNewDevice && mailEnabled) {
            try {
                emailService.sendNewLoginAlertEmail(
                        user.getEmail(),
                        user.getFirstName(),
                        deviceLabel,
                        ip
                );
                log.info("⚠️ NEW DEVICE ALERT sent to {} — IP: {}, Device: {}", user.getEmail(), ip, deviceLabel);
            } catch (Exception e) {
                log.error("Failed to send new device alert email to {}", user.getEmail(), e);
            }
        }

        if (isNewDevice) {
            log.info("🆕 NEW DEVICE LOGIN: {} from IP {} ({}) method={}",
                    user.getEmail(), ip, deviceLabel, method);
        }
    }

    /**
     * Get recent login sessions for a user.
     */
    public List<LoginSession> getRecentSessions(User user) {
        return loginSessionRepository.findTop10ByUserOrderByCreatedAtDesc(user);
    }

    /**
     * Extract client IP, handling X-Forwarded-For proxy header.
     */
    private String extractIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    /**
     * Parse a user-agent string into a human-friendly device label.
     */
    private String parseDeviceLabel(String userAgent) {
        if (userAgent == null || userAgent.isBlank()) return "Unknown Device";

        String browser = "Unknown Browser";
        String os = "Unknown OS";

        // Detect browser
        if (userAgent.contains("Edg/")) browser = "Edge";
        else if (userAgent.contains("Chrome/") && !userAgent.contains("Edg/")) browser = "Chrome";
        else if (userAgent.contains("Firefox/")) browser = "Firefox";
        else if (userAgent.contains("Safari/") && !userAgent.contains("Chrome/")) browser = "Safari";
        else if (userAgent.contains("OPR/") || userAgent.contains("Opera")) browser = "Opera";

        // Detect OS
        if (userAgent.contains("Windows")) os = "Windows";
        else if (userAgent.contains("Macintosh") || userAgent.contains("Mac OS")) os = "macOS";
        else if (userAgent.contains("Linux") && !userAgent.contains("Android")) os = "Linux";
        else if (userAgent.contains("Android")) os = "Android";
        else if (userAgent.contains("iPhone") || userAgent.contains("iPad")) os = "iOS";

        return browser + " on " + os;
    }
}
