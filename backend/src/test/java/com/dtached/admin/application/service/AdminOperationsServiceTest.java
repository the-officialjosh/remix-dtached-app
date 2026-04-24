package com.dtached.admin.application.service;

import com.dtached.audit.api.response.RosterMovementDTO;
import com.dtached.team.api.response.TeamRequestDTO;
import com.dtached.platform.domain.entity.PlatformSetting;
import com.dtached.player.domain.entity.Player;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamRequest;
import com.dtached.platform.infrastructure.repository.PlatformSettingRepository;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.audit.infrastructure.repository.RosterMovementRepository;
import com.dtached.registration.infrastructure.repository.EventRegistrationRepository;
import com.dtached.team.infrastructure.repository.TeamOnboardingRequestRepository;
import com.dtached.team.infrastructure.repository.TeamRequestRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import com.dtached.team.application.service.TransferService;

/**
 * Service-level tests for AdminOperationsService, covering issue #264:
 * the player join-request approval (setTeam/setStatus/save) is now
 * a @Transactional service method rather than inline controller logic.
 */
@ExtendWith(MockitoExtension.class)
class AdminOperationsServiceTest {

    @Mock private TeamRequestRepository teamRequestRepository;
    @Mock private PlayerRepository playerRepository;
    @Mock private PlatformSettingRepository platformSettingRepository;
    @Mock private RosterMovementRepository rosterMovementRepository;
    @Mock private EventRegistrationRepository eventRegistrationRepository;
    @Mock private com.dtached.registration.infrastructure.repository.EventRegistrationPlayerRepository eventRegistrationPlayerRepository;
    @Mock private TeamOnboardingRequestRepository teamOnboardingRequestRepository;
    @Mock private TransferService transferService;

    @InjectMocks private AdminOperationsService service;

    // ─── approveRequest — JOIN (#264) ───

    @Test
    void approveRequest_joinType_setsPlayerOnTeamAndApprovesRequest() {
        Player player = new Player();
        Team team = Team.builder().id(10L).build();

        TeamRequest request = new TeamRequest();
        request.setId(1L);
        request.setRequestType("JOIN");
        request.setPlayer(player);
        request.setTeam(team);

        when(teamRequestRepository.findById(1L)).thenReturn(Optional.of(request));

        service.approveRequest(1L);

        // Player must be placed on the team with ON_TEAM status
        assertThat(player.getTeam()).isEqualTo(team);
        assertThat(player.getStatus()).isEqualTo("ON_TEAM");
        verify(playerRepository).save(player);

        // Request must be marked APPROVED
        assertThat(request.getStatus()).isEqualTo("APPROVED");
        verify(teamRequestRepository).save(request);

        // Transfer service must NOT be called for JOIN type
        verify(transferService, never()).approveTransfer(any());
    }

    @Test
    void approveRequest_transferType_delegatesToTransferService() {
        TeamRequest request = new TeamRequest();
        request.setId(2L);
        request.setRequestType("TRANSFER");

        when(teamRequestRepository.findById(2L)).thenReturn(Optional.of(request));

        service.approveRequest(2L);

        verify(transferService).approveTransfer(2L);
        verify(playerRepository, never()).save(any());
    }

    @Test
    void approveRequest_notFound_throwsRuntimeException() {
        when(teamRequestRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.approveRequest(99L))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Request not found");
    }

    // ─── rejectRequest ───

    @Test
    void rejectRequest_joinType_setsStatusRejected() {
        TeamRequest request = new TeamRequest();
        request.setId(3L);
        request.setRequestType("JOIN");

        when(teamRequestRepository.findById(3L)).thenReturn(Optional.of(request));

        service.rejectRequest(3L);

        assertThat(request.getStatus()).isEqualTo("REJECTED");
        verify(teamRequestRepository).save(request);
        verify(transferService, never()).rejectTransfer(any());
    }

    @Test
    void rejectRequest_transferType_delegatesToTransferService() {
        TeamRequest request = new TeamRequest();
        request.setId(4L);
        request.setRequestType("TRANSFER");

        when(teamRequestRepository.findById(4L)).thenReturn(Optional.of(request));

        service.rejectRequest(4L);

        verify(transferService).rejectTransfer(4L);
        verify(teamRequestRepository, never()).save(any());
    }

    // ─── getPendingRequests ───

    @Test
    void getPendingRequests_returnsMappedDTOs() {
        TeamRequest r = new TeamRequest();
        r.setId(5L);
        r.setStatus("PENDING");
        r.setRequestType("JOIN");

        when(teamRequestRepository.findByStatus("PENDING")).thenReturn(List.of(r));

        List<TeamRequestDTO> result = service.getPendingRequests();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getId()).isEqualTo(5L);
    }

    // ─── getAllSettings ───

    @Test
    void getAllSettings_returnsKeyValueMap() {
        PlatformSetting s = PlatformSetting.builder()
                .settingKey("registration_open").settingValue("true").build();
        when(platformSettingRepository.findAll()).thenReturn(List.of(s));

        Map<String, String> result = service.getAllSettings();

        assertThat(result).containsEntry("registration_open", "true");
    }

    // ─── updateSettings ───

    @Test
    void updateSettings_updatesExistingSetting() {
        PlatformSetting existing = PlatformSetting.builder()
                .settingKey("registration_open").settingValue("false").build();
        when(platformSettingRepository.findById("registration_open"))
                .thenReturn(Optional.of(existing));

        service.updateSettings(Map.of("registration_open", "true"));

        assertThat(existing.getSettingValue()).isEqualTo("true");
        verify(platformSettingRepository).save(existing);
    }

    @Test
    void updateSettings_createsNewSettingWhenNotFound() {
        when(platformSettingRepository.findById("new_key")).thenReturn(Optional.empty());

        service.updateSettings(Map.of("new_key", "new_value"));

        ArgumentCaptor<PlatformSetting> captor = ArgumentCaptor.forClass(PlatformSetting.class);
        verify(platformSettingRepository).save(captor.capture());
        assertThat(captor.getValue().getSettingKey()).isEqualTo("new_key");
        assertThat(captor.getValue().getSettingValue()).isEqualTo("new_value");
    }

    // ─── getRosterMovements ───

    @Test
    void getRosterMovements_returnsEmptyListWhenNone() {
        when(rosterMovementRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of());

        List<RosterMovementDTO> result = service.getRosterMovements();

        assertThat(result).isEmpty();
    }

    // ─── getOperationsOverview (K.1-K.4) ───

    @Test
    void getOperationsOverview_includesTeamOnboardingCounts() {
        when(eventRegistrationRepository.countByEventAndDivision()).thenReturn(List.of());
        when(teamOnboardingRequestRepository.countByStatus("APPLIED")).thenReturn(4L);
        when(teamOnboardingRequestRepository.countByStatus("APPROVED")).thenReturn(12L);
        when(teamOnboardingRequestRepository.countByStatus("REJECTED")).thenReturn(2L);

        var overview = service.getOperationsOverview();

        assertThat(overview.getTeams()).isNotNull();
        assertThat(overview.getTeams().getApplied()).isEqualTo(4L);
        assertThat(overview.getTeams().getApproved()).isEqualTo(12L);
        assertThat(overview.getTeams().getRejected()).isEqualTo(2L);
        assertThat(overview.getTeams().getTotal()).isEqualTo(18L);
    }

    @Test
    void getOperationsOverview_computesRosterCompletionRatio() {
        when(eventRegistrationRepository.countByEventAndDivision()).thenReturn(List.of());
        when(teamOnboardingRequestRepository.countByStatus(any())).thenReturn(0L);
        when(eventRegistrationRepository.rosterCompletionAggregate())
                .thenReturn(List.<Object[]>of(new Object[]{5L, 60L, 2L}));
        when(eventRegistrationPlayerRepository.count()).thenReturn(30L);

        var overview = service.getOperationsOverview();

        assertThat(overview.getRoster()).isNotNull();
        assertThat(overview.getRoster().getTotalRegistrations()).isEqualTo(5L);
        assertThat(overview.getRoster().getTotalSlotsPurchased()).isEqualTo(60L);
        assertThat(overview.getRoster().getTotalSlotsFilled()).isEqualTo(30L);
        assertThat(overview.getRoster().getTeamsRosterComplete()).isEqualTo(2L);
        assertThat(overview.getRoster().getCompletionRatio()).isEqualTo(0.5);
    }

    @Test
    void getOperationsOverview_rosterCompletionHandlesZeroSlots() {
        when(eventRegistrationRepository.countByEventAndDivision()).thenReturn(List.of());
        when(teamOnboardingRequestRepository.countByStatus(any())).thenReturn(0L);
        when(eventRegistrationRepository.rosterCompletionAggregate())
                .thenReturn(List.<Object[]>of(new Object[]{0L, 0L, 0L}));
        when(eventRegistrationPlayerRepository.count()).thenReturn(0L);

        var overview = service.getOperationsOverview();

        assertThat(overview.getRoster().getCompletionRatio())
                .as("division-by-zero must be guarded to 0.0").isEqualTo(0.0);
    }

    @Test
    void getOperationsOverview_foldsRegistrationCountsByEvent() {
        when(teamOnboardingRequestRepository.countByStatus(any())).thenReturn(0L);
        when(eventRegistrationRepository.rosterCompletionAggregate())
                .thenReturn(List.<Object[]>of(new Object[]{0L, 0L, 0L}));
        when(eventRegistrationPlayerRepository.count()).thenReturn(0L);
        // Two events: eventA has Elite(2) and 16U(1); eventB has null-division(1).
        when(eventRegistrationRepository.countByEventAndDivision()).thenReturn(List.of(
                new Object[]{1L, "Spring Cup", 10L, "Elite", 2L},
                new Object[]{1L, "Spring Cup", 11L, "16U", 1L},
                new Object[]{2L, "Fall Classic", null, null, 1L}
        ));

        var overview = service.getOperationsOverview();

        assertThat(overview.getRegistrations()).isNotNull();
        assertThat(overview.getRegistrations().getTotal()).isEqualTo(4L);
        assertThat(overview.getRegistrations().getByEvent()).hasSize(2);

        var spring = overview.getRegistrations().getByEvent().get(0);
        assertThat(spring.getEventName()).isEqualTo("Spring Cup");
        assertThat(spring.getCount()).isEqualTo(3L);
        assertThat(spring.getByDivision()).hasSize(2);

        var fall = overview.getRegistrations().getByEvent().get(1);
        assertThat(fall.getEventName()).isEqualTo("Fall Classic");
        assertThat(fall.getCount()).isEqualTo(1L);
        assertThat(fall.getByDivision().get(0).getDivisionId()).isNull();
    }
}
