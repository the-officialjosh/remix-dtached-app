package com.dtached.admin.infrastructure.scheduled;

import com.dtached.admin.api.response.DashboardStatsDTO;
import com.dtached.payment.domain.entity.Payment;
import com.dtached.team.domain.entity.TeamOnboardingRequest;
import com.dtached.payment.infrastructure.repository.PaymentRepository;
import com.dtached.team.infrastructure.repository.TeamOnboardingRequestRepository;
import com.dtached.admin.application.service.AdminDashboardService;
import com.dtached.notification.application.service.EmailService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
@Slf4j
public class AdminDigestJob {

    @Value("${app.admin.email:admin@dtached.com}")
    private String adminEmail;

    @Value("${app.mail.enabled:false}")
    private boolean mailEnabled;

    private final AdminDashboardService adminDashboardService;
    private final PaymentRepository paymentRepository;
    private final TeamOnboardingRequestRepository onboardingRequestRepository;
    private final EmailService emailService;

    @Scheduled(cron = "0 0 22 * * *") // 10 PM daily
    public void sendDailyDigest() {
        if (!mailEnabled || adminEmail == null || adminEmail.isBlank()) {
            log.info("Admin digest skipped (mail disabled or no admin email)");
            return;
        }

        log.info("Generating admin daily digest...");

        DashboardStatsDTO stats = adminDashboardService.getDashboardStats();

        LocalDateTime startOfDay = LocalDate.now().atStartOfDay();
        List<TeamOnboardingRequest> todayRequests = onboardingRequestRepository.findByCreatedAtAfter(startOfDay);
        List<Payment> todayPayments = paymentRepository.findByCreatedAtAfter(startOfDay);

        Map<String, String> vars = new HashMap<>();
        vars.put("date", LocalDate.now().format(DateTimeFormatter.ofPattern("MMMM d, yyyy")));
        vars.put("total_users", String.valueOf(stats.getTotalUsers()));
        vars.put("total_teams", String.valueOf(stats.getTotalTeams()));
        vars.put("total_players", String.valueOf(stats.getTotalPlayers()));
        vars.put("pending_teams", String.valueOf(stats.getPendingTeams()));
        vars.put("free_agents", String.valueOf(stats.getFreeAgents()));
        vars.put("pending_coach_apps", String.valueOf(stats.getPendingCoachApps()));
        vars.put("unverified_players", String.valueOf(stats.getUnverifiedPlayers()));
        vars.put("total_events", String.valueOf(stats.getTotalEvents()));
        vars.put("new_requests_count", String.valueOf(todayRequests.size()));
        vars.put("new_payments_count", String.valueOf(todayPayments.size()));
        vars.put("new_requests_section", buildRequestsHtml(todayRequests));
        vars.put("new_payments_section", buildPaymentsHtml(todayPayments));

        emailService.sendAdminDigest(adminEmail, vars);
        log.info("Admin digest sent to {}", adminEmail);
    }

    private String buildRequestsHtml(List<TeamOnboardingRequest> requests) {
        if (requests.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (TeamOnboardingRequest r : requests) {
            sb.append("<tr><td style='padding:6px 12px;border-bottom:1px solid #333;color:#ccc;font-size:13px'>")
                    .append(r.getTeamName())
                    .append("</td><td style='padding:6px 12px;border-bottom:1px solid #333;color:#ccc;font-size:13px'>")
                    .append(r.getCoachEmail())
                    .append("</td><td style='padding:6px 12px;border-bottom:1px solid #333;color:#ccc;font-size:13px'>")
                    .append(r.getStatus())
                    .append("</td></tr>");
        }
        return sb.toString();
    }

    private String buildPaymentsHtml(List<Payment> payments) {
        if (payments.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (Payment p : payments) {
            String amount = p.getAmountCents() != null ? String.format("$%.2f", p.getAmountCents() / 100.0) : "$0.00";
            sb.append("<tr><td style='padding:6px 12px;border-bottom:1px solid #333;color:#ccc;font-size:13px'>")
                    .append(p.getPaymentType())
                    .append("</td><td style='padding:6px 12px;border-bottom:1px solid #333;color:#ccc;font-size:13px'>")
                    .append(amount)
                    .append("</td><td style='padding:6px 12px;border-bottom:1px solid #333;color:#ccc;font-size:13px'>")
                    .append(p.getStatus())
                    .append("</td></tr>");
        }
        return sb.toString();
    }
}
