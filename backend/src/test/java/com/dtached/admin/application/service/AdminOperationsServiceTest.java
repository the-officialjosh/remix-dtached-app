package com.dtached.admin.application.service;

import com.dtached.audit.api.response.RosterMovementDTO;
import com.dtached.team.api.response.TeamRequestDTO;
import com.dtached.platform.domain.entity.PlatformSetting;
import com.dtached.player.domain.entity.Player;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamRequest;
import com.dtached.checkin.infrastructure.repository.EventCheckInRepository;
import com.dtached.event.port.EventQueryPort;
import com.dtached.media.infrastructure.repository.MediaRepository;
import com.dtached.payment.infrastructure.repository.PaymentRepository;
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
import static org.assertj.core.api.Assertions.within;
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
    @Mock private PaymentRepository paymentRepository;
    @Mock private EventQueryPort eventQueryPort;
    @Mock private MediaRepository mediaRepository;
    @Mock private EventCheckInRepository eventCheckInRepository;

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

    /** Stubs payment, game, media, and check-in repo methods with empty lists (safe default for K.1-K.5 tests). */
    private void stubPaymentReposEmpty() {
        when(paymentRepository.paymentStatusAggregate()).thenReturn(List.of());
        when(paymentRepository.paymentsByEventAggregate()).thenReturn(List.of());
        when(eventQueryPort.scheduleCompletionByEvent()).thenReturn(List.of());
        when(eventQueryPort.gameStatusCountsByEvent()).thenReturn(List.of());
        when(mediaRepository.mediaActivityByEvent()).thenReturn(List.of());
        when(eventCheckInRepository.checkInProgressByEvent()).thenReturn(List.of());
    }

    @Test
    void getOperationsOverview_includesTeamOnboardingCounts() {
        stubPaymentReposEmpty();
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
        stubPaymentReposEmpty();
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
        stubPaymentReposEmpty();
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
        stubPaymentReposEmpty();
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

    // ─── getOperationsOverview — K.5 payment completion (issue #834) ───

    /**
     * Seeds status aggregate rows: COMPLETED:8, PENDING:2, FAILED:1.
     * Expected: paidCount=8, totalPayments=11, percentage≈0.727.
     */
    @Test
    void getOperationsOverview_computesPaymentCompletionBuckets() {
        when(eventRegistrationRepository.countByEventAndDivision()).thenReturn(List.of());
        when(teamOnboardingRequestRepository.countByStatus(any())).thenReturn(0L);
        when(eventRegistrationRepository.rosterCompletionAggregate())
                .thenReturn(List.<Object[]>of(new Object[]{0L, 0L, 0L}));
        when(eventRegistrationPlayerRepository.count()).thenReturn(0L);
        when(paymentRepository.paymentsByEventAggregate()).thenReturn(List.of());
        when(eventQueryPort.scheduleCompletionByEvent()).thenReturn(List.of());
        when(mediaRepository.mediaActivityByEvent()).thenReturn(List.of());
        when(eventCheckInRepository.checkInProgressByEvent()).thenReturn(List.of());

        // status, count, sumAmountCents
        when(paymentRepository.paymentStatusAggregate()).thenReturn(List.of(
                new Object[]{"COMPLETED", 8L, 400000L},   // 8 paid, $4000
                new Object[]{"PENDING",   2L,  80000L},   // 2 pending, $800
                new Object[]{"FAILED",    1L,      0L}    // 1 failed, $0
        ));

        var overview = service.getOperationsOverview();
        var payments = overview.getPayments();

        assertThat(payments).isNotNull();
        assertThat(payments.getTotalPayments()).isEqualTo(11L);
        assertThat(payments.getPaidCount()).isEqualTo(8L);
        assertThat(payments.getPendingCount()).isEqualTo(2L);
        assertThat(payments.getFailedCount()).isEqualTo(1L);
        assertThat(payments.getRefundedCount()).isEqualTo(0L);
        assertThat(payments.getTotalRevenueCents()).isEqualTo(400000L);
        assertThat(payments.getExpectedRevenueCents()).isEqualTo(480000L);
        assertThat(payments.getCurrency()).isEqualTo("CAD");
        // 8/11 ≈ 0.7272...
        assertThat(payments.getCompletionPercentage())
                .as("8 of 11 payments complete → ~0.727")
                .isCloseTo(8.0 / 11.0, within(0.0001));
        assertThat(payments.getByEvent()).isEmpty();
    }

    /** Empty aggregates must yield 0.0 percentage with no NPE. */
    @Test
    void getOperationsOverview_paymentCompletionHandlesZeroPayments() {
        when(eventRegistrationRepository.countByEventAndDivision()).thenReturn(List.of());
        when(teamOnboardingRequestRepository.countByStatus(any())).thenReturn(0L);
        when(eventRegistrationRepository.rosterCompletionAggregate())
                .thenReturn(List.<Object[]>of(new Object[]{0L, 0L, 0L}));
        when(eventRegistrationPlayerRepository.count()).thenReturn(0L);
        when(paymentRepository.paymentStatusAggregate()).thenReturn(List.of());
        when(paymentRepository.paymentsByEventAggregate()).thenReturn(List.of());
        when(eventQueryPort.scheduleCompletionByEvent()).thenReturn(List.of());
        when(mediaRepository.mediaActivityByEvent()).thenReturn(List.of());
        when(eventCheckInRepository.checkInProgressByEvent()).thenReturn(List.of());

        var overview = service.getOperationsOverview();
        var payments = overview.getPayments();

        assertThat(payments).isNotNull();
        assertThat(payments.getTotalPayments()).isEqualTo(0L);
        assertThat(payments.getCompletionPercentage())
                .as("zero-payment guard must return 0.0").isEqualTo(0.0);
        assertThat(payments.getByEvent()).isEmpty();
    }

    /**
     * Two event buckets returned by the per-event aggregate; verifies the
     * service correctly maps each row into an {@code EventBucket}.
     */
    @Test
    void getOperationsOverview_paymentCompletionFoldsByEvent() {
        when(eventRegistrationRepository.countByEventAndDivision()).thenReturn(List.of());
        when(teamOnboardingRequestRepository.countByStatus(any())).thenReturn(0L);
        when(eventRegistrationRepository.rosterCompletionAggregate())
                .thenReturn(List.<Object[]>of(new Object[]{0L, 0L, 0L}));
        when(eventRegistrationPlayerRepository.count()).thenReturn(0L);
        when(paymentRepository.paymentStatusAggregate()).thenReturn(List.of());
        when(eventQueryPort.scheduleCompletionByEvent()).thenReturn(List.of());
        when(mediaRepository.mediaActivityByEvent()).thenReturn(List.of());
        when(eventCheckInRepository.checkInProgressByEvent()).thenReturn(List.of());

        // eventId, eventName, totalCount, paidCount, paidRevenueCents
        when(paymentRepository.paymentsByEventAggregate()).thenReturn(List.of(
                new Object[]{1L, "Spring Cup",   5L, 4L, 200000L},
                new Object[]{2L, "Fall Classic", 3L, 2L, 100000L}
        ));

        var overview = service.getOperationsOverview();
        var payments = overview.getPayments();

        assertThat(payments.getByEvent()).hasSize(2);

        var springBucket = payments.getByEvent().get(0);
        assertThat(springBucket.getEventId()).isEqualTo(1L);
        assertThat(springBucket.getEventName()).isEqualTo("Spring Cup");
        assertThat(springBucket.getTotalPayments()).isEqualTo(5L);
        assertThat(springBucket.getPaidCount()).isEqualTo(4L);
        assertThat(springBucket.getTotalRevenueCents()).isEqualTo(200000L);
        assertThat(springBucket.getCompletionPercentage())
                .as("4/5 = 0.8").isCloseTo(0.8, within(0.0001));

        var fallBucket = payments.getByEvent().get(1);
        assertThat(fallBucket.getEventId()).isEqualTo(2L);
        assertThat(fallBucket.getEventName()).isEqualTo("Fall Classic");
        assertThat(fallBucket.getTotalPayments()).isEqualTo(3L);
        assertThat(fallBucket.getPaidCount()).isEqualTo(2L);
        assertThat(fallBucket.getTotalRevenueCents()).isEqualTo(100000L);
        assertThat(fallBucket.getCompletionPercentage())
                .as("2/3 ≈ 0.667").isCloseTo(2.0 / 3.0, within(0.0001));
    }

    // ─── getOperationsOverview — K.6 schedule completion (issue #839) ───

    /** Stubs repos for a minimal K.6/K.7/K.8/K.9-focused overview call (no NPE on unrelated widgets). */
    private void stubOtherReposEmpty() {
        when(paymentRepository.paymentStatusAggregate()).thenReturn(List.of());
        when(paymentRepository.paymentsByEventAggregate()).thenReturn(List.of());
        when(eventRegistrationRepository.countByEventAndDivision()).thenReturn(List.of());
        when(teamOnboardingRequestRepository.countByStatus(any())).thenReturn(0L);
        when(eventRegistrationRepository.rosterCompletionAggregate())
                .thenReturn(List.<Object[]>of(new Object[]{0L, 0L, 0L}));
        when(eventRegistrationPlayerRepository.count()).thenReturn(0L);
        when(eventQueryPort.gameStatusCountsByEvent()).thenReturn(List.of());
        when(mediaRepository.mediaActivityByEvent()).thenReturn(List.of());
        when(eventCheckInRepository.checkInProgressByEvent()).thenReturn(List.of());
    }

    /**
     * One event with 10 total games and 7 scheduled: expect top-level 10/7/0.7
     * and a single-element byEvent list.
     */
    @Test
    void getOperationsOverview_computesScheduleCompletion() {
        stubOtherReposEmpty();
        // eventId, eventName, totalGames, scheduledGames
        when(eventQueryPort.scheduleCompletionByEvent()).thenReturn(List.<Object[]>of(
                new Object[]{1L, "Spring Cup", 10L, 7L}
        ));

        var overview = service.getOperationsOverview();
        var schedule = overview.getSchedule();

        assertThat(schedule).isNotNull();
        assertThat(schedule.getTotalGames()).isEqualTo(10L);
        assertThat(schedule.getScheduledGames()).isEqualTo(7L);
        assertThat(schedule.getCompletionPercentage())
                .as("7/10 = 0.7").isCloseTo(0.7, within(0.0001));
        assertThat(schedule.getByEvent()).hasSize(1);
        var bucket = schedule.getByEvent().get(0);
        assertThat(bucket.getEventId()).isEqualTo(1L);
        assertThat(bucket.getEventName()).isEqualTo("Spring Cup");
        assertThat(bucket.getTotalGames()).isEqualTo(10L);
        assertThat(bucket.getScheduledGames()).isEqualTo(7L);
        assertThat(bucket.getCompletionPercentage()).isCloseTo(0.7, within(0.0001));
    }

    /** Empty aggregate (no games anywhere): expect 0/0/0.0 and empty byEvent. */
    @Test
    void getOperationsOverview_scheduleCompletionHandlesZeroGames() {
        stubOtherReposEmpty();
        when(eventQueryPort.scheduleCompletionByEvent()).thenReturn(List.of());

        var overview = service.getOperationsOverview();
        var schedule = overview.getSchedule();

        assertThat(schedule).isNotNull();
        assertThat(schedule.getTotalGames()).isEqualTo(0L);
        assertThat(schedule.getScheduledGames()).isEqualTo(0L);
        assertThat(schedule.getCompletionPercentage())
                .as("division-by-zero must be guarded to 0.0").isEqualTo(0.0);
        assertThat(schedule.getByEvent()).isEmpty();
    }

    /**
     * Two events with different game totals: top-level sums must be the sum of both
     * buckets, and both buckets must be present in byEvent.
     * Event A: total=4, scheduled=4. Event B: total=6, scheduled=3.
     * Expected top-level: total=10, scheduled=7, pct=0.7.
     */
    @Test
    void getOperationsOverview_scheduleCompletionFoldsAcrossEvents() {
        stubOtherReposEmpty();
        when(eventQueryPort.scheduleCompletionByEvent()).thenReturn(List.<Object[]>of(
                new Object[]{1L, "Summer Bowl", 4L, 4L},
                new Object[]{2L, "Fall Classic", 6L, 3L}
        ));

        var overview = service.getOperationsOverview();
        var schedule = overview.getSchedule();

        assertThat(schedule.getTotalGames()).isEqualTo(10L);
        assertThat(schedule.getScheduledGames()).isEqualTo(7L);
        assertThat(schedule.getCompletionPercentage())
                .as("7/10 = 0.7").isCloseTo(0.7, within(0.0001));
        assertThat(schedule.getByEvent()).hasSize(2);

        var bucketA = schedule.getByEvent().get(0);
        assertThat(bucketA.getEventId()).isEqualTo(1L);
        assertThat(bucketA.getTotalGames()).isEqualTo(4L);
        assertThat(bucketA.getScheduledGames()).isEqualTo(4L);
        assertThat(bucketA.getCompletionPercentage())
                .as("4/4 = 1.0").isCloseTo(1.0, within(0.0001));

        var bucketB = schedule.getByEvent().get(1);
        assertThat(bucketB.getEventId()).isEqualTo(2L);
        assertThat(bucketB.getTotalGames()).isEqualTo(6L);
        assertThat(bucketB.getScheduledGames()).isEqualTo(3L);
        assertThat(bucketB.getCompletionPercentage())
                .as("3/6 = 0.5").isCloseTo(0.5, within(0.0001));
    }

    /**
     * Null eventId/eventName bucket (row[0]==null, row[1]==null) must be unpacked
     * gracefully — the service should not NPE and should propagate nulls into the DTO.
     */
    @Test
    void getOperationsOverview_scheduleCompletionHandlesNullEventBucket() {
        stubOtherReposEmpty();
        when(eventQueryPort.scheduleCompletionByEvent()).thenReturn(List.<Object[]>of(
                new Object[]{null, null, 3L, 2L}
        ));

        var overview = service.getOperationsOverview();
        var schedule = overview.getSchedule();

        assertThat(schedule).isNotNull();
        assertThat(schedule.getByEvent()).hasSize(1);

        var bucket = schedule.getByEvent().get(0);
        assertThat(bucket.getEventId()).isNull();
        assertThat(bucket.getEventName()).isNull();
        assertThat(bucket.getTotalGames()).isEqualTo(3L);
        assertThat(bucket.getScheduledGames()).isEqualTo(2L);
        assertThat(bucket.getCompletionPercentage())
                .as("2/3 ≈ 0.667").isCloseTo(2.0 / 3.0, within(1e-6));
    }

    // ─── getOperationsOverview — K.7 game status counts (issue #844) ───

    /**
     * One event with a full mix of statuses: total=10, live=2 (LIVE+HALFTIME),
     * final=5 (FINAL+FORFEIT+NO_CONTEST), postponed=1, cancelled=1, scheduled=1.
     * Asserts top-level totals and the single byEvent bucket.
     */
    @Test
    void getOperationsOverview_computesGameStatusCountsHappyPath() {
        stubOtherReposEmpty();
        when(eventQueryPort.scheduleCompletionByEvent()).thenReturn(List.of());
        // row: eventId, eventName, total, live, final, postponed, cancelled, scheduled
        when(eventQueryPort.gameStatusCountsByEvent()).thenReturn(List.<Object[]>of(
                new Object[]{1L, "Spring Cup", 10L, 2L, 5L, 1L, 1L, 1L}
        ));

        var overview = service.getOperationsOverview();
        var games = overview.getGames();

        assertThat(games).isNotNull();
        assertThat(games.getTotalGames()).isEqualTo(10L);
        assertThat(games.getLiveCount()).isEqualTo(2L);
        assertThat(games.getFinalCount()).isEqualTo(5L);
        assertThat(games.getPostponedCount()).isEqualTo(1L);
        assertThat(games.getCancelledCount()).isEqualTo(1L);
        assertThat(games.getScheduledCount()).isEqualTo(1L);
        assertThat(games.getByEvent()).hasSize(1);

        var bucket = games.getByEvent().get(0);
        assertThat(bucket.getEventId()).isEqualTo(1L);
        assertThat(bucket.getEventName()).isEqualTo("Spring Cup");
        assertThat(bucket.getTotalGames()).isEqualTo(10L);
        assertThat(bucket.getLiveCount()).isEqualTo(2L);
        assertThat(bucket.getFinalCount()).isEqualTo(5L);
        assertThat(bucket.getPostponedCount()).isEqualTo(1L);
        assertThat(bucket.getCancelledCount()).isEqualTo(1L);
        assertThat(bucket.getScheduledCount()).isEqualTo(1L);
    }

    /** Empty aggregate (no games at all): all top-level counters must be 0, byEvent empty. */
    @Test
    void getOperationsOverview_gameStatusCountsZero() {
        stubOtherReposEmpty();
        when(eventQueryPort.scheduleCompletionByEvent()).thenReturn(List.of());
        when(eventQueryPort.gameStatusCountsByEvent()).thenReturn(List.of());

        var overview = service.getOperationsOverview();
        var games = overview.getGames();

        assertThat(games).isNotNull();
        assertThat(games.getTotalGames()).isEqualTo(0L);
        assertThat(games.getLiveCount()).isEqualTo(0L);
        assertThat(games.getFinalCount()).isEqualTo(0L);
        assertThat(games.getPostponedCount()).isEqualTo(0L);
        assertThat(games.getCancelledCount()).isEqualTo(0L);
        assertThat(games.getScheduledCount()).isEqualTo(0L);
        assertThat(games.getByEvent()).isEmpty();
    }

    /**
     * Two events: top-level counters must be the sums across both buckets.
     * Event A: total=4, live=1, final=2, postponed=0, cancelled=0, scheduled=1.
     * Event B: total=6, live=0, final=4, postponed=1, cancelled=1, scheduled=0.
     * Expected top-level: total=10, live=1, final=6, postponed=1, cancelled=1, scheduled=1.
     */
    @Test
    void getOperationsOverview_gameStatusCountsFoldsAcrossEvents() {
        stubOtherReposEmpty();
        when(eventQueryPort.scheduleCompletionByEvent()).thenReturn(List.of());
        when(eventQueryPort.gameStatusCountsByEvent()).thenReturn(List.<Object[]>of(
                new Object[]{1L, "Summer Bowl",  4L, 1L, 2L, 0L, 0L, 1L},
                new Object[]{2L, "Fall Classic", 6L, 0L, 4L, 1L, 1L, 0L}
        ));

        var overview = service.getOperationsOverview();
        var games = overview.getGames();

        assertThat(games.getTotalGames()).isEqualTo(10L);
        assertThat(games.getLiveCount()).isEqualTo(1L);
        assertThat(games.getFinalCount()).isEqualTo(6L);
        assertThat(games.getPostponedCount()).isEqualTo(1L);
        assertThat(games.getCancelledCount()).isEqualTo(1L);
        assertThat(games.getScheduledCount()).isEqualTo(1L);
        assertThat(games.getByEvent()).hasSize(2);

        var bucketA = games.getByEvent().get(0);
        assertThat(bucketA.getEventId()).isEqualTo(1L);
        assertThat(bucketA.getTotalGames()).isEqualTo(4L);
        assertThat(bucketA.getLiveCount()).isEqualTo(1L);

        var bucketB = games.getByEvent().get(1);
        assertThat(bucketB.getEventId()).isEqualTo(2L);
        assertThat(bucketB.getTotalGames()).isEqualTo(6L);
        assertThat(bucketB.getFinalCount()).isEqualTo(4L);
    }

    /**
     * Null eventId/eventName bucket must surface with null ids and correct counts.
     * Verifies the service does not NPE on {@code row[0] == null}.
     */
    @Test
    void getOperationsOverview_gameStatusCountsHandlesNullEventBucket() {
        stubOtherReposEmpty();
        when(eventQueryPort.scheduleCompletionByEvent()).thenReturn(List.of());
        when(eventQueryPort.gameStatusCountsByEvent()).thenReturn(List.<Object[]>of(
                new Object[]{null, null, 3L, 1L, 1L, 0L, 1L, 0L}
        ));

        var overview = service.getOperationsOverview();
        var games = overview.getGames();

        assertThat(games).isNotNull();
        assertThat(games.getTotalGames()).isEqualTo(3L);
        assertThat(games.getLiveCount()).isEqualTo(1L);
        assertThat(games.getFinalCount()).isEqualTo(1L);
        assertThat(games.getCancelledCount()).isEqualTo(1L);
        assertThat(games.getByEvent()).hasSize(1);

        var bucket = games.getByEvent().get(0);
        assertThat(bucket.getEventId()).isNull();
        assertThat(bucket.getEventName()).isNull();
        assertThat(bucket.getTotalGames()).isEqualTo(3L);
        assertThat(bucket.getLiveCount()).isEqualTo(1L);
        assertThat(bucket.getCancelledCount()).isEqualTo(1L);
    }

    // ─── getOperationsOverview — K.9 media activity (issue #858) ───

    /**
     * One event, 10 media assets: 6 PUBLIC, 3 DRAFT, 1 UNLISTED.
     * Asserts top-level totals and the single byEvent bucket.
     * uploadedCount must equal totalAssets (domain invariant).
     */
    @Test
    void getOperationsOverview_computesMediaActivityHappyPath() {
        stubOtherReposEmpty();
        when(eventQueryPort.scheduleCompletionByEvent()).thenReturn(List.of());
        // row: eventId, eventName, total, publishedCount, draftCount, unlistedCount
        when(mediaRepository.mediaActivityByEvent()).thenReturn(List.<Object[]>of(
                new Object[]{1L, "Spring Cup", 10L, 6L, 3L, 1L}
        ));

        var overview = service.getOperationsOverview();
        var media = overview.getMedia();

        assertThat(media).isNotNull();
        assertThat(media.getTotalAssets()).isEqualTo(10L);
        assertThat(media.getUploadedCount()).isEqualTo(10L);
        assertThat(media.getPublishedCount()).isEqualTo(6L);
        assertThat(media.getDraftCount()).isEqualTo(3L);
        assertThat(media.getUnlistedCount()).isEqualTo(1L);
        assertThat(media.getByEvent()).hasSize(1);

        var bucket = media.getByEvent().get(0);
        assertThat(bucket.getEventId()).isEqualTo(1L);
        assertThat(bucket.getEventName()).isEqualTo("Spring Cup");
        assertThat(bucket.getTotalAssets()).isEqualTo(10L);
        assertThat(bucket.getPublishedCount()).isEqualTo(6L);
        assertThat(bucket.getDraftCount()).isEqualTo(3L);
        assertThat(bucket.getUnlistedCount()).isEqualTo(1L);
    }

    /** Empty aggregate (no media anywhere): all top-level counters must be 0, byEvent empty. */
    @Test
    void getOperationsOverview_mediaActivityZero() {
        stubOtherReposEmpty();
        when(eventQueryPort.scheduleCompletionByEvent()).thenReturn(List.of());
        when(mediaRepository.mediaActivityByEvent()).thenReturn(List.of());

        var overview = service.getOperationsOverview();
        var media = overview.getMedia();

        assertThat(media).isNotNull();
        assertThat(media.getTotalAssets()).isEqualTo(0L);
        assertThat(media.getUploadedCount()).isEqualTo(0L);
        assertThat(media.getPublishedCount()).isEqualTo(0L);
        assertThat(media.getDraftCount()).isEqualTo(0L);
        assertThat(media.getUnlistedCount()).isEqualTo(0L);
        assertThat(media.getByEvent()).isEmpty();
    }

    /**
     * Two events: top-level counters must be the sums across both buckets.
     * Event A: total=5, published=3, draft=2, unlisted=0.
     * Event B: total=7, published=1, draft=4, unlisted=2.
     * Expected top-level: total=12, published=4, draft=6, unlisted=2.
     */
    @Test
    void getOperationsOverview_mediaActivityFoldsAcrossEvents() {
        stubOtherReposEmpty();
        when(eventQueryPort.scheduleCompletionByEvent()).thenReturn(List.of());
        when(mediaRepository.mediaActivityByEvent()).thenReturn(List.<Object[]>of(
                new Object[]{1L, "Summer Bowl",  5L, 3L, 2L, 0L},
                new Object[]{2L, "Fall Classic", 7L, 1L, 4L, 2L}
        ));

        var overview = service.getOperationsOverview();
        var media = overview.getMedia();

        assertThat(media.getTotalAssets()).isEqualTo(12L);
        assertThat(media.getUploadedCount()).isEqualTo(12L);
        assertThat(media.getPublishedCount()).isEqualTo(4L);
        assertThat(media.getDraftCount()).isEqualTo(6L);
        assertThat(media.getUnlistedCount()).isEqualTo(2L);
        assertThat(media.getByEvent()).hasSize(2);

        var bucketA = media.getByEvent().get(0);
        assertThat(bucketA.getEventId()).isEqualTo(1L);
        assertThat(bucketA.getTotalAssets()).isEqualTo(5L);
        assertThat(bucketA.getPublishedCount()).isEqualTo(3L);

        var bucketB = media.getByEvent().get(1);
        assertThat(bucketB.getEventId()).isEqualTo(2L);
        assertThat(bucketB.getTotalAssets()).isEqualTo(7L);
        assertThat(bucketB.getDraftCount()).isEqualTo(4L);
    }

    /**
     * Null eventId/eventName bucket (media not linked to any event) must surface
     * with null ids and correct counts. Verifies the service does not NPE on
     * {@code row[0] == null}.
     */
    @Test
    void getOperationsOverview_mediaActivityHandlesNullEventBucket() {
        stubOtherReposEmpty();
        when(eventQueryPort.scheduleCompletionByEvent()).thenReturn(List.of());
        when(mediaRepository.mediaActivityByEvent()).thenReturn(List.<Object[]>of(
                new Object[]{null, null, 4L, 1L, 2L, 1L}
        ));

        var overview = service.getOperationsOverview();
        var media = overview.getMedia();

        assertThat(media).isNotNull();
        assertThat(media.getTotalAssets()).isEqualTo(4L);
        assertThat(media.getUploadedCount()).isEqualTo(4L);
        assertThat(media.getPublishedCount()).isEqualTo(1L);
        assertThat(media.getDraftCount()).isEqualTo(2L);
        assertThat(media.getUnlistedCount()).isEqualTo(1L);
        assertThat(media.getByEvent()).hasSize(1);

        var bucket = media.getByEvent().get(0);
        assertThat(bucket.getEventId()).isNull();
        assertThat(bucket.getEventName()).isNull();
        assertThat(bucket.getTotalAssets()).isEqualTo(4L);
        assertThat(bucket.getPublishedCount()).isEqualTo(1L);
        assertThat(bucket.getDraftCount()).isEqualTo(2L);
        assertThat(bucket.getUnlistedCount()).isEqualTo(1L);
    }

    // ─── getOperationsOverview — K.8 check-in progress (issue #852) ───

    /**
     * One event, 10 check-in rows: 7 CHECKED_IN, 3 outstanding (any non-CHECKED_IN).
     * Asserts top-level totals, completion percentage, and the single byEvent bucket.
     */
    @Test
    void getOperationsOverview_computesCheckInProgressHappyPath() {
        stubOtherReposEmpty();
        when(eventQueryPort.scheduleCompletionByEvent()).thenReturn(List.of());
        // row: eventId, eventName, expectedCount (total rows), checkedInCount
        when(eventCheckInRepository.checkInProgressByEvent()).thenReturn(List.<Object[]>of(
                new Object[]{1L, "Spring Cup", 10L, 7L}
        ));

        var overview = service.getOperationsOverview();
        var checkin = overview.getCheckin();

        assertThat(checkin).isNotNull();
        assertThat(checkin.getExpectedCount()).isEqualTo(10L);
        assertThat(checkin.getCheckedInCount()).isEqualTo(7L);
        assertThat(checkin.getOutstandingCount()).isEqualTo(3L);
        assertThat(checkin.getCompletionPercentage())
                .as("7/10 = 0.7").isCloseTo(0.7, within(0.0001));
        assertThat(checkin.getByEvent()).hasSize(1);

        var bucket = checkin.getByEvent().get(0);
        assertThat(bucket.getEventId()).isEqualTo(1L);
        assertThat(bucket.getEventName()).isEqualTo("Spring Cup");
        assertThat(bucket.getExpectedCount()).isEqualTo(10L);
        assertThat(bucket.getCheckedInCount()).isEqualTo(7L);
        assertThat(bucket.getOutstandingCount()).isEqualTo(3L);
        assertThat(bucket.getCompletionPercentage()).isCloseTo(0.7, within(0.0001));
    }

    /** Empty aggregate (no check-in rows): all top-level counters must be 0, byEvent empty. */
    @Test
    void getOperationsOverview_checkInProgressZero() {
        stubOtherReposEmpty();
        when(eventQueryPort.scheduleCompletionByEvent()).thenReturn(List.of());
        when(eventCheckInRepository.checkInProgressByEvent()).thenReturn(List.of());

        var overview = service.getOperationsOverview();
        var checkin = overview.getCheckin();

        assertThat(checkin).isNotNull();
        assertThat(checkin.getExpectedCount()).isEqualTo(0L);
        assertThat(checkin.getCheckedInCount()).isEqualTo(0L);
        assertThat(checkin.getOutstandingCount()).isEqualTo(0L);
        assertThat(checkin.getCompletionPercentage())
                .as("zero-row guard must return 0.0").isEqualTo(0.0);
        assertThat(checkin.getByEvent()).isEmpty();
    }

    /**
     * Two events: top-level counters must be the sums across both buckets.
     * Event A: expected=4, checkedIn=4 → 100% completion.
     * Event B: expected=6, checkedIn=2 → ~33% completion.
     * Top-level: expected=10, checkedIn=6, outstanding=4, percentage=0.6.
     */
    @Test
    void getOperationsOverview_checkInProgressFoldsAcrossEvents() {
        stubOtherReposEmpty();
        when(eventQueryPort.scheduleCompletionByEvent()).thenReturn(List.of());
        when(eventCheckInRepository.checkInProgressByEvent()).thenReturn(List.<Object[]>of(
                new Object[]{1L, "Summer Bowl",  4L, 4L},
                new Object[]{2L, "Fall Classic", 6L, 2L}
        ));

        var overview = service.getOperationsOverview();
        var checkin = overview.getCheckin();

        assertThat(checkin.getExpectedCount()).isEqualTo(10L);
        assertThat(checkin.getCheckedInCount()).isEqualTo(6L);
        assertThat(checkin.getOutstandingCount()).isEqualTo(4L);
        assertThat(checkin.getCompletionPercentage())
                .as("6/10 = 0.6").isCloseTo(0.6, within(0.0001));
        assertThat(checkin.getByEvent()).hasSize(2);

        var bucketA = checkin.getByEvent().get(0);
        assertThat(bucketA.getEventId()).isEqualTo(1L);
        assertThat(bucketA.getExpectedCount()).isEqualTo(4L);
        assertThat(bucketA.getCheckedInCount()).isEqualTo(4L);
        assertThat(bucketA.getOutstandingCount()).isEqualTo(0L);
        assertThat(bucketA.getCompletionPercentage()).isCloseTo(1.0, within(0.0001));

        var bucketB = checkin.getByEvent().get(1);
        assertThat(bucketB.getEventId()).isEqualTo(2L);
        assertThat(bucketB.getExpectedCount()).isEqualTo(6L);
        assertThat(bucketB.getCheckedInCount()).isEqualTo(2L);
        assertThat(bucketB.getOutstandingCount()).isEqualTo(4L);
        assertThat(bucketB.getCompletionPercentage())
                .as("2/6 ≈ 0.333").isCloseTo(2.0 / 6.0, within(0.0001));
    }

    /**
     * Null eventId/eventName bucket must surface with null ids and correct counts.
     * Verifies the service does not NPE on {@code row[0] == null}. In production the
     * {@code event_id NOT NULL} constraint makes this row structurally unreachable,
     * but the service handles it defensively for symmetry with sibling K-group widgets.
     */
    @Test
    void getOperationsOverview_checkInProgressHandlesNullEventBucket() {
        stubOtherReposEmpty();
        when(eventQueryPort.scheduleCompletionByEvent()).thenReturn(List.of());
        when(eventCheckInRepository.checkInProgressByEvent()).thenReturn(List.<Object[]>of(
                new Object[]{null, null, 5L, 3L}
        ));

        var overview = service.getOperationsOverview();
        var checkin = overview.getCheckin();

        assertThat(checkin).isNotNull();
        assertThat(checkin.getExpectedCount()).isEqualTo(5L);
        assertThat(checkin.getCheckedInCount()).isEqualTo(3L);
        assertThat(checkin.getOutstandingCount()).isEqualTo(2L);
        assertThat(checkin.getByEvent()).hasSize(1);

        var bucket = checkin.getByEvent().get(0);
        assertThat(bucket.getEventId()).isNull();
        assertThat(bucket.getEventName()).isNull();
        assertThat(bucket.getExpectedCount()).isEqualTo(5L);
        assertThat(bucket.getCheckedInCount()).isEqualTo(3L);
        assertThat(bucket.getOutstandingCount()).isEqualTo(2L);
    }
}
