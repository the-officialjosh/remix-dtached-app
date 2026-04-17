package com.dtached.service;

import com.dtached.model.EventRegistration;
import com.dtached.model.Payment;
import com.dtached.model.Player;
import com.dtached.model.Team;
import com.dtached.repository.EventRegistrationRepository;
import com.dtached.repository.PaymentRepository;
import com.dtached.repository.PlayerRepository;
import com.dtached.repository.TeamRepository;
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
}
