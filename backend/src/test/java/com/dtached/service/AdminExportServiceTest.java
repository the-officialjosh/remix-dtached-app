package com.dtached.service;

import com.dtached.model.EventRegistration;
import com.dtached.model.Payment;
import com.dtached.model.Player;
import com.dtached.model.Team;
import com.dtached.repository.EventRegistrationRepository;
import com.dtached.repository.PaymentRepository;
import com.dtached.repository.PlayerRepository;
import com.dtached.repository.TeamRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

/**
 * Service-level tests for AdminExportService — verifies that each export method
 * fetches the correct entity list and delegates CSV generation to CsvExportService.
 */
@ExtendWith(MockitoExtension.class)
class AdminExportServiceTest {

    @Mock private PlayerRepository playerRepository;
    @Mock private TeamRepository teamRepository;
    @Mock private EventRegistrationRepository eventRegistrationRepository;
    @Mock private PaymentRepository paymentRepository;
    @Mock private CsvExportService csvExportService;

    @InjectMocks private AdminExportService service;

    @Test
    void exportPlayersCsv_fetchesAllPlayersAndDelegatesToCsvService() {
        Player p = new Player();
        when(playerRepository.findAll()).thenReturn(List.of(p));
        when(csvExportService.exportPlayers(List.of(p))).thenReturn("csv-data");

        String result = service.exportPlayersCsv();

        assertThat(result).isEqualTo("csv-data");
        verify(playerRepository).findAll();
        verify(csvExportService).exportPlayers(List.of(p));
    }

    @Test
    void exportTeamsCsv_fetchesAllTeamsAndDelegatesToCsvService() {
        Team t = new Team();
        when(teamRepository.findAll()).thenReturn(List.of(t));
        when(csvExportService.exportTeams(List.of(t))).thenReturn("teams-csv");

        String result = service.exportTeamsCsv();

        assertThat(result).isEqualTo("teams-csv");
        verify(teamRepository).findAll();
        verify(csvExportService).exportTeams(List.of(t));
    }

    @Test
    void exportRegistrationsCsv_fetchesAllRegistrationsAndDelegatesToCsvService() {
        EventRegistration reg = new EventRegistration();
        when(eventRegistrationRepository.findAll()).thenReturn(List.of(reg));
        when(csvExportService.exportRegistrations(List.of(reg))).thenReturn("regs-csv");

        String result = service.exportRegistrationsCsv();

        assertThat(result).isEqualTo("regs-csv");
        verify(eventRegistrationRepository).findAll();
        verify(csvExportService).exportRegistrations(List.of(reg));
    }

    @Test
    void exportPaymentsCsv_fetchesAllPaymentsAndDelegatesToCsvService() {
        Payment payment = new Payment();
        when(paymentRepository.findAll()).thenReturn(List.of(payment));
        when(csvExportService.exportPayments(List.of(payment))).thenReturn("payments-csv");

        String result = service.exportPaymentsCsv();

        assertThat(result).isEqualTo("payments-csv");
        verify(paymentRepository).findAll();
        verify(csvExportService).exportPayments(List.of(payment));
    }
}
