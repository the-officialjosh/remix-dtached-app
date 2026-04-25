package com.dtached.admin.application.service;

import com.dtached.registration.domain.entity.EventRegistration;
import com.dtached.payment.domain.entity.Payment;
import com.dtached.player.domain.entity.Player;
import com.dtached.team.domain.entity.Team;
import com.dtached.admin.api.response.OperationsOverviewDTO;
import com.dtached.registration.infrastructure.repository.EventRegistrationRepository;
import com.dtached.payment.infrastructure.repository.PaymentRepository;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.team.domain.entity.TeamOnboardingRequest;
import com.dtached.team.infrastructure.repository.TeamOnboardingRequestRepository;
import com.dtached.team.infrastructure.repository.TeamRepository;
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
    @Mock private TeamOnboardingRequestRepository teamOnboardingRequestRepository;
    @Mock private AdminOperationsService adminOperationsService;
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

    // ── K.11 (#858) — analytics exports ──

    @Test
    void exportTeamOnboardingRequestsCsv_fetchesOrderedListAndDelegates() {
        TeamOnboardingRequest req = TeamOnboardingRequest.builder().teamName("X").build();
        when(teamOnboardingRequestRepository.findAllByOrderByCreatedAtDesc())
                .thenReturn(List.of(req));
        when(csvExportService.exportTeamOnboardingRequests(List.of(req)))
                .thenReturn("onboarding-csv");

        String result = service.exportTeamOnboardingRequestsCsv();

        assertThat(result).isEqualTo("onboarding-csv");
        verify(teamOnboardingRequestRepository).findAllByOrderByCreatedAtDesc();
    }

    @Test
    void exportOpsOverviewCsv_pullsLiveOverviewAndDelegates() {
        OperationsOverviewDTO overview = OperationsOverviewDTO.builder().build();
        when(adminOperationsService.getOperationsOverview()).thenReturn(overview);
        when(csvExportService.exportOpsOverview(overview)).thenReturn("overview-csv");

        String result = service.exportOpsOverviewCsv();

        assertThat(result).isEqualTo("overview-csv");
        verify(adminOperationsService).getOperationsOverview();
    }
}
