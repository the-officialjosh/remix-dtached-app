package com.dtached.admin.infrastructure.scheduled;

import com.dtached.notification.application.service.EmailService;

import com.dtached.admin.infrastructure.scheduled.AdminDigestJob;
import com.dtached.admin.application.service.AdminDashboardService;
import com.dtached.admin.api.response.DashboardStatsDTO;
import com.dtached.payment.infrastructure.repository.PaymentRepository;
import com.dtached.team.infrastructure.repository.TeamOnboardingRequestRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminDigestJobTest {

    @Mock private AdminDashboardService adminDashboardService;
    @Mock private PaymentRepository paymentRepository;
    @Mock private TeamOnboardingRequestRepository onboardingRequestRepository;
    @Mock private EmailService emailService;
    @InjectMocks private AdminDigestJob job;

    @Test
    void sendDailyDigest_shouldSkipWhenMailDisabled() {
        ReflectionTestUtils.setField(job, "mailEnabled", false);
        ReflectionTestUtils.setField(job, "adminEmail", "admin@test.com");

        job.sendDailyDigest();

        verify(emailService, never()).sendAdminDigest(anyString(), anyMap());
    }

    @Test
    void sendDailyDigest_shouldSkipWhenNoAdminEmail() {
        ReflectionTestUtils.setField(job, "mailEnabled", true);
        ReflectionTestUtils.setField(job, "adminEmail", "");

        job.sendDailyDigest();

        verify(emailService, never()).sendAdminDigest(anyString(), anyMap());
    }

    @Test
    void sendDailyDigest_shouldCallEmailService() {
        ReflectionTestUtils.setField(job, "mailEnabled", true);
        ReflectionTestUtils.setField(job, "adminEmail", "admin@test.com");

        when(adminDashboardService.getDashboardStats()).thenReturn(DashboardStatsDTO.builder()
                .totalUsers(10).totalTeams(3).totalPlayers(25)
                .pendingTeams(1).freeAgents(5).pendingCoachApps(2)
                .unverifiedPlayers(8).totalEvents(4).build());
        when(onboardingRequestRepository.findByCreatedAtAfter(any())).thenReturn(List.of());
        when(paymentRepository.findByCreatedAtAfter(any())).thenReturn(List.of());

        job.sendDailyDigest();

        verify(emailService).sendAdminDigest(eq("admin@test.com"), anyMap());
    }
}
