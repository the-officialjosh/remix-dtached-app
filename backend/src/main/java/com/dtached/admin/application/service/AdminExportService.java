package com.dtached.admin.application.service;

import com.dtached.registration.domain.entity.EventRegistration;
import com.dtached.payment.domain.entity.Payment;
import com.dtached.player.domain.entity.Player;
import com.dtached.team.domain.entity.Team;
import com.dtached.registration.infrastructure.repository.EventRegistrationRepository;
import com.dtached.payment.infrastructure.repository.PaymentRepository;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.team.infrastructure.repository.TeamOnboardingRequestRepository;
import com.dtached.team.infrastructure.repository.TeamRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Service that fetches all data needed for admin CSV exports.
 * Keeps repository access out of AdminExportController.
 */
@Service
@RequiredArgsConstructor
public class AdminExportService {

    private final PlayerRepository playerRepository;
    private final TeamRepository teamRepository;
    private final EventRegistrationRepository eventRegistrationRepository;
    private final PaymentRepository paymentRepository;
    private final TeamOnboardingRequestRepository teamOnboardingRequestRepository;
    private final AdminOperationsService adminOperationsService;
    private final CsvExportService csvExportService;

    @Transactional(readOnly = true)
    public String exportPlayersCsv() {
        List<Player> players = playerRepository.findAll();
        return csvExportService.exportPlayers(players);
    }

    @Transactional(readOnly = true)
    public String exportTeamsCsv() {
        List<Team> teams = teamRepository.findAll();
        return csvExportService.exportTeams(teams);
    }

    @Transactional(readOnly = true)
    public String exportRegistrationsCsv() {
        List<EventRegistration> registrations = eventRegistrationRepository.findAll();
        return csvExportService.exportRegistrations(registrations);
    }

    @Transactional(readOnly = true)
    public String exportPaymentsCsv() {
        List<Payment> payments = paymentRepository.findAll();
        return csvExportService.exportPayments(payments);
    }

    // ─── K.11 (#858) — additional analytics exports ───

    @Transactional(readOnly = true)
    public String exportTeamOnboardingRequestsCsv() {
        var requests = teamOnboardingRequestRepository.findAllByOrderByCreatedAtDesc();
        return csvExportService.exportTeamOnboardingRequests(requests);
    }

    @Transactional(readOnly = true)
    public String exportOpsOverviewCsv() {
        return csvExportService.exportOpsOverview(adminOperationsService.getOperationsOverview());
    }
}
