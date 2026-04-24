package com.dtached.admin.application.service;

import com.dtached.admin.api.response.CheckInProgressDTO;
import com.dtached.admin.api.response.GameStatusCountsDTO;
import com.dtached.admin.api.response.MediaActivityDTO;
import com.dtached.admin.api.response.OperationsOverviewDTO;
import com.dtached.admin.api.response.PaymentCompletionDTO;
import com.dtached.admin.api.response.RegistrationCountsDTO;
import com.dtached.admin.api.response.RosterCompletionDTO;
import com.dtached.admin.api.response.ScheduleCompletionDTO;
import com.dtached.admin.api.response.TeamOnboardingCountsDTO;
import com.dtached.audit.api.response.RosterMovementDTO;
import com.dtached.team.api.response.TeamRequestDTO;
import com.dtached.platform.domain.entity.PlatformSetting;
import com.dtached.checkin.infrastructure.repository.EventCheckInRepository;
import com.dtached.event.port.EventQueryPort;
import com.dtached.media.infrastructure.repository.MediaRepository;
import com.dtached.payment.infrastructure.repository.PaymentRepository;
import com.dtached.platform.infrastructure.repository.PlatformSettingRepository;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.audit.infrastructure.repository.RosterMovementRepository;
import com.dtached.registration.infrastructure.repository.EventRegistrationPlayerRepository;
import com.dtached.registration.infrastructure.repository.EventRegistrationRepository;
import com.dtached.team.infrastructure.repository.TeamOnboardingRequestRepository;
import com.dtached.team.infrastructure.repository.TeamRequestRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import com.dtached.team.application.service.TransferService;

/**
 * Service for admin operational actions that don't fit an existing domain service:
 * - team-join request approvals/rejections (addressing #264)
 * - platform settings CRUD
 * - roster movement audit trail reads
 */
@Service
@RequiredArgsConstructor
public class AdminOperationsService {

    private final TeamRequestRepository teamRequestRepository;
    private final PlayerRepository playerRepository;
    private final PlatformSettingRepository platformSettingRepository;
    private final RosterMovementRepository rosterMovementRepository;
    private final EventRegistrationRepository eventRegistrationRepository;
    private final EventRegistrationPlayerRepository eventRegistrationPlayerRepository;
    private final TeamOnboardingRequestRepository teamOnboardingRequestRepository;
    private final TransferService transferService;
    private final PaymentRepository paymentRepository;
    private final EventQueryPort eventQueryPort;
    private final MediaRepository mediaRepository;
    private final EventCheckInRepository eventCheckInRepository;

    // ─── Request listing ───

    public List<TeamRequestDTO> getPendingRequests() {
        return teamRequestRepository.findByStatus("PENDING")
                .stream().map(TeamRequestDTO::from).toList();
    }

    // ─── Approve request (#264 fix) ───

    /**
     * Approves a join or transfer request.
     * For JOIN type: sets player onto the team and marks request APPROVED — all in one
     * transactional unit. Previously this logic lived directly in the controller (issue #264).
     * For TRANSFER type: delegates to TransferService.approveTransfer.
     */
    @Transactional
    public void approveRequest(Long requestId) {
        var request = teamRequestRepository.findById(requestId)
                .orElseThrow(() -> new RuntimeException("Request not found"));

        if ("TRANSFER".equals(request.getRequestType())) {
            transferService.approveTransfer(requestId);
        } else {
            var player = request.getPlayer();
            request.getTeam().addPlayer(player);
            playerRepository.save(player);
            request.setStatus("APPROVED");
            teamRequestRepository.save(request);
        }
    }

    // ─── Reject request ───

    @Transactional
    public void rejectRequest(Long requestId) {
        var request = teamRequestRepository.findById(requestId)
                .orElseThrow(() -> new RuntimeException("Request not found"));

        if ("TRANSFER".equals(request.getRequestType())) {
            transferService.rejectTransfer(requestId);
        } else {
            request.setStatus("REJECTED");
            teamRequestRepository.save(request);
        }
    }

    // ─── Platform settings ───

    @Transactional(readOnly = true)
    public Map<String, String> getAllSettings() {
        var settings = platformSettingRepository.findAll();
        var map = new LinkedHashMap<String, String>();
        for (var s : settings) {
            map.put(s.getSettingKey(), s.getSettingValue());
        }
        return map;
    }

    @Transactional
    public void updateSettings(Map<String, String> updates) {
        for (var entry : updates.entrySet()) {
            var setting = platformSettingRepository.findById(entry.getKey())
                    .orElse(PlatformSetting.builder()
                            .settingKey(entry.getKey()).build());
            setting.setSettingValue(entry.getValue());
            setting.setUpdatedAt(LocalDateTime.now());
            platformSettingRepository.save(setting);
        }
    }

    // ─── Roster movement audit trail ───

    @Transactional(readOnly = true)
    public List<RosterMovementDTO> getRosterMovements() {
        return rosterMovementRepository.findAllByOrderByCreatedAtDesc()
                .stream().map(RosterMovementDTO::from).toList();
    }

    // ─── Operations overview (issue #799) ───

    /**
     * Aggregates admin operations widgets into a single envelope.
     *
     * <p>Widget fields populated by in-flight feature groups (payments,
     * schedule, games, check-in, media, performers) remain {@code null}
     * until those groups land. The frontend renders missing fields as
     * "coming soon" placeholders.
     */
    @Transactional(readOnly = true)
    public OperationsOverviewDTO getOperationsOverview() {
        return OperationsOverviewDTO.builder()
                .registrations(computeRegistrationCounts())
                .teams(computeTeamOnboardingCounts())
                .roster(computeRosterCompletion())
                .payments(computePaymentCompletion())
                .schedule(computeScheduleCompletion())
                .games(computeGameStatusCounts())
                .checkin(computeCheckInProgress())
                .media(computeMediaActivity())
                .build();
    }

    // ─── K.4 roster completion widget (issue #828) ───

    /**
     * Folds aggregate registration + player counts into
     * {@link RosterCompletionDTO}. {@code slotsFilled} is a live count of
     * active {@code EventRegistrationPlayer} rows (soft-deletes honored
     * by the repository). {@code teamsRosterComplete} counts
     * registrations with {@code rosterLocked = true}.
     */
    private RosterCompletionDTO computeRosterCompletion() {
        var rows = eventRegistrationRepository.rosterCompletionAggregate();
        long totalRegs = 0;
        long slotsPurchased = 0;
        long locked = 0;
        if (!rows.isEmpty() && rows.get(0) != null) {
            Object[] row = rows.get(0);
            totalRegs = row[0] == null ? 0 : ((Number) row[0]).longValue();
            slotsPurchased = row[1] == null ? 0 : ((Number) row[1]).longValue();
            locked = row[2] == null ? 0 : ((Number) row[2]).longValue();
        }
        long slotsFilled = eventRegistrationPlayerRepository.count();
        double ratio = slotsPurchased == 0 ? 0.0
                : Math.min(1.0, (double) slotsFilled / (double) slotsPurchased);
        return RosterCompletionDTO.builder()
                .totalRegistrations(totalRegs)
                .totalSlotsPurchased(slotsPurchased)
                .totalSlotsFilled(slotsFilled)
                .teamsRosterComplete(locked)
                .completionRatio(ratio)
                .build();
    }

    // ─── K.5 payment completion widget (issue #834) ───

    /**
     * Aggregates payment status counts and CAD revenue totals into
     * {@link PaymentCompletionDTO}. Exposes aggregate counts and cents only —
     * no Stripe session/intent IDs, no player PII, no card data.
     *
     * <p>Status buckets:
     * <ul>
     *   <li>COMPLETED → paidCount + totalRevenueCents</li>
     *   <li>PENDING → pendingCount + expectedRevenueCents (added to COMPLETED sum)</li>
     *   <li>FAILED, DISPUTED → failedCount</li>
     *   <li>REFUNDED, PARTIALLY_REFUNDED → refundedCount</li>
     * </ul>
     */
    private PaymentCompletionDTO computePaymentCompletion() {
        var statusRows = paymentRepository.paymentStatusAggregate();

        long totalPayments = 0;
        long paidCount = 0;
        long pendingCount = 0;
        long failedCount = 0;
        long refundedCount = 0;
        long totalRevenueCents = 0;
        long expectedRevenueCents = 0;

        for (Object[] row : statusRows) {
            String status = (String) row[0];
            long count = ((Number) row[1]).longValue();
            long sumCents = ((Number) row[2]).longValue();

            totalPayments += count;

            switch (status) {
                case "COMPLETED" -> {
                    paidCount += count;
                    totalRevenueCents += sumCents;
                    expectedRevenueCents += sumCents;
                }
                case "PENDING" -> {
                    pendingCount += count;
                    expectedRevenueCents += sumCents;
                }
                case "FAILED", "DISPUTED" -> failedCount += count;
                case "REFUNDED", "PARTIALLY_REFUNDED" -> refundedCount += count;
                default -> { /* unknown status — count toward total but no bucket */ }
            }
        }

        double completionPercentage = totalPayments == 0 ? 0.0
                : (double) paidCount / (double) totalPayments;

        var byEvent = buildEventBuckets(paymentRepository.paymentsByEventAggregate());

        return PaymentCompletionDTO.builder()
                .totalPayments(totalPayments)
                .paidCount(paidCount)
                .pendingCount(pendingCount)
                .failedCount(failedCount)
                .refundedCount(refundedCount)
                .completionPercentage(completionPercentage)
                .totalRevenueCents(totalRevenueCents)
                .expectedRevenueCents(expectedRevenueCents)
                .currency("CAD")
                .byEvent(byEvent)
                .build();
    }

    private List<PaymentCompletionDTO.EventBucket> buildEventBuckets(List<Object[]> rows) {
        var buckets = new ArrayList<PaymentCompletionDTO.EventBucket>();
        for (Object[] row : rows) {
            Long eventId = row[0] == null ? null : ((Number) row[0]).longValue();
            String eventName = (String) row[1];
            long total = ((Number) row[2]).longValue();
            long paid = ((Number) row[3]).longValue();
            long revenueCents = ((Number) row[4]).longValue();
            double pct = total == 0 ? 0.0 : (double) paid / (double) total;

            buckets.add(PaymentCompletionDTO.EventBucket.builder()
                    .eventId(eventId)
                    .eventName(eventName)
                    .totalPayments(total)
                    .paidCount(paid)
                    .totalRevenueCents(revenueCents)
                    .completionPercentage(pct)
                    .build());
        }
        return buckets;
    }

    // ─── K.6 schedule completion widget (issue #839) ───

    /**
     * Aggregates game scheduling counts from {@link GameRepository#scheduleCompletionByEvent()}
     * into a {@link ScheduleCompletionDTO}.
     *
     * <p>A game counts as "scheduled" when its {@code startTime} is non-null and its
     * {@code status} is not {@code 'postponed'} or {@code 'cancelled'}. The top-level
     * {@code totalGames} and {@code scheduledGames} are the sums of all per-event buckets.
     * {@code completionPercentage} is {@code 0.0} when {@code totalGames == 0}.
     */
    private ScheduleCompletionDTO computeScheduleCompletion() {
        var rows = eventQueryPort.scheduleCompletionByEvent();
        var buckets = new ArrayList<ScheduleCompletionDTO.EventBucket>();
        long totalGames = 0;
        long scheduledGames = 0;

        for (Object[] row : rows) {
            Long eventId = row[0] == null ? null : ((Number) row[0]).longValue();
            String eventName = (String) row[1];
            long total = ((Number) row[2]).longValue();
            long scheduled = ((Number) row[3]).longValue();
            double pct = total == 0 ? 0.0 : (double) scheduled / (double) total;

            totalGames += total;
            scheduledGames += scheduled;

            buckets.add(ScheduleCompletionDTO.EventBucket.builder()
                    .eventId(eventId)
                    .eventName(eventName)
                    .totalGames(total)
                    .scheduledGames(scheduled)
                    .completionPercentage(pct)
                    .build());
        }

        double overallPct = totalGames == 0 ? 0.0 : (double) scheduledGames / (double) totalGames;

        return ScheduleCompletionDTO.builder()
                .totalGames(totalGames)
                .scheduledGames(scheduledGames)
                .completionPercentage(overallPct)
                .byEvent(buckets)
                .build();
    }

    // ─── K.7 game status counts widget (issue #844) ───

    /**
     * Aggregates game status counts from {@link com.dtached.event.infrastructure.repository.GameRepository#gameStatusCountsByEvent()}
     * into a {@link GameStatusCountsDTO}.
     *
     * <p>Status bucketing:
     * <ul>
     *   <li>liveCount — LIVE + HALFTIME</li>
     *   <li>finalCount — FINAL + FORFEIT + NO_CONTEST</li>
     *   <li>postponedCount — POSTPONED</li>
     *   <li>cancelledCount — CANCELLED</li>
     *   <li>scheduledCount — SCHEDULED</li>
     * </ul>
     * Top-level totals are the sums of all per-event buckets.
     */
    private GameStatusCountsDTO computeGameStatusCounts() {
        var rows = eventQueryPort.gameStatusCountsByEvent();
        var buckets = new ArrayList<GameStatusCountsDTO.EventBucket>();

        long totalGames = 0;
        long liveCount = 0;
        long finalCount = 0;
        long postponedCount = 0;
        long cancelledCount = 0;
        long scheduledCount = 0;

        for (Object[] row : rows) {
            Long eventId = row[0] == null ? null : ((Number) row[0]).longValue();
            String eventName = (String) row[1];
            long total = ((Number) row[2]).longValue();
            long live = ((Number) row[3]).longValue();
            long fin = ((Number) row[4]).longValue();
            long postponed = ((Number) row[5]).longValue();
            long cancelled = ((Number) row[6]).longValue();
            long scheduled = ((Number) row[7]).longValue();

            totalGames += total;
            liveCount += live;
            finalCount += fin;
            postponedCount += postponed;
            cancelledCount += cancelled;
            scheduledCount += scheduled;

            buckets.add(GameStatusCountsDTO.EventBucket.builder()
                    .eventId(eventId)
                    .eventName(eventName)
                    .totalGames(total)
                    .liveCount(live)
                    .finalCount(fin)
                    .postponedCount(postponed)
                    .cancelledCount(cancelled)
                    .scheduledCount(scheduled)
                    .build());
        }

        return GameStatusCountsDTO.builder()
                .totalGames(totalGames)
                .liveCount(liveCount)
                .finalCount(finalCount)
                .postponedCount(postponedCount)
                .cancelledCount(cancelledCount)
                .scheduledCount(scheduledCount)
                .byEvent(buckets)
                .build();
    }

    // ─── K.8 check-in progress widget (issue #852) ───

    /**
     * Aggregates per-event {@code event_check_in} rows from
     * {@link EventCheckInRepository#checkInProgressByEvent()} into a
     * {@link CheckInProgressDTO}.
     *
     * <p>The repository returns rows of
     * {@code [eventId, eventName, expectedCount, checkedInCount]}. Outstanding
     * is derived as {@code expectedCount - checkedInCount} (PENDING + FLAGGED +
     * DENIED). Per the {@link CheckInProgressDTO} class Javadoc, "expected" is
     * interpreted as "rows the operator has touched" — {@code event_check_in}
     * rows are created lazily on first scan/decision rather than seeded from
     * the registered roster, so the table does not yet enumerate the universe
     * of expected players.
     *
     * <p>Top-level totals are the sums of all per-event buckets;
     * {@code completionPercentage} is guarded to {@code 0.0} when the table
     * is empty.
     */
    private CheckInProgressDTO computeCheckInProgress() {
        var rows = eventCheckInRepository.checkInProgressByEvent();
        var buckets = new ArrayList<CheckInProgressDTO.EventBucket>();

        long expectedTotal = 0;
        long checkedInTotal = 0;

        for (Object[] row : rows) {
            Long eventId = row[0] == null ? null : ((Number) row[0]).longValue();
            String eventName = (String) row[1];
            long expected = ((Number) row[2]).longValue();
            long checkedIn = ((Number) row[3]).longValue();
            long outstanding = expected - checkedIn;
            double pct = expected == 0 ? 0.0 : (double) checkedIn / (double) expected;

            expectedTotal += expected;
            checkedInTotal += checkedIn;

            buckets.add(CheckInProgressDTO.EventBucket.builder()
                    .eventId(eventId)
                    .eventName(eventName)
                    .expectedCount(expected)
                    .checkedInCount(checkedIn)
                    .outstandingCount(outstanding)
                    .completionPercentage(pct)
                    .build());
        }

        long outstandingTotal = expectedTotal - checkedInTotal;
        double overallPct = expectedTotal == 0 ? 0.0
                : (double) checkedInTotal / (double) expectedTotal;

        return CheckInProgressDTO.builder()
                .expectedCount(expectedTotal)
                .checkedInCount(checkedInTotal)
                .outstandingCount(outstandingTotal)
                .completionPercentage(overallPct)
                .byEvent(buckets)
                .build();
    }

    // ─── K.9 media activity widget (issue #858) ───

    /**
     * Aggregates media visibility counts from {@link MediaRepository#mediaActivityByEvent()}
     * into a {@link MediaActivityDTO}.
     *
     * <p>Terminology mapping from the original spec to this domain:
     * <ul>
     *   <li>{@code uploadedCount} == {@code totalAssets}: every {@code Media} row is
     *       already uploaded (no pre-upload / in-flight state in the model).</li>
     *   <li>{@code publishedCount}: rows with {@code visibility = PUBLIC}.</li>
     *   <li>{@code draftCount}: rows with {@code visibility = DRAFT}.</li>
     *   <li>{@code unlistedCount}: rows with {@code visibility = UNLISTED}.</li>
     *   <li>"processing" omitted — no such domain concept.</li>
     * </ul>
     *
     * <p>Top-level totals are the sums of all per-event buckets.
     * Media not linked to any event (player/team-scoped) surfaces as a null-event
     * bucket sorted last.
     */
    private MediaActivityDTO computeMediaActivity() {
        var rows = mediaRepository.mediaActivityByEvent();
        var buckets = new ArrayList<MediaActivityDTO.EventBucket>();

        long totalAssets = 0;
        long publishedCount = 0;
        long draftCount = 0;
        long unlistedCount = 0;

        for (Object[] row : rows) {
            Long eventId = row[0] == null ? null : ((Number) row[0]).longValue();
            String eventName = (String) row[1];
            long total = ((Number) row[2]).longValue();
            long published = ((Number) row[3]).longValue();
            long draft = ((Number) row[4]).longValue();
            long unlisted = ((Number) row[5]).longValue();

            totalAssets += total;
            publishedCount += published;
            draftCount += draft;
            unlistedCount += unlisted;

            buckets.add(MediaActivityDTO.EventBucket.builder()
                    .eventId(eventId)
                    .eventName(eventName)
                    .totalAssets(total)
                    .publishedCount(published)
                    .draftCount(draft)
                    .unlistedCount(unlisted)
                    .build());
        }

        return MediaActivityDTO.builder()
                .totalAssets(totalAssets)
                .uploadedCount(totalAssets)
                .publishedCount(publishedCount)
                .draftCount(draftCount)
                .unlistedCount(unlistedCount)
                .byEvent(buckets)
                .build();
    }

    // ─── K.3 team onboarding counts (issue #821) ───

    /**
     * Counts {@code TeamOnboardingRequest} rows grouped by status bucket.
     * Values mirror those written by {@code TeamOnboardingService}:
     * APPLIED / APPROVED / REJECTED.
     */
    private TeamOnboardingCountsDTO computeTeamOnboardingCounts() {
        long applied = teamOnboardingRequestRepository.countByStatus("APPLIED");
        long approved = teamOnboardingRequestRepository.countByStatus("APPROVED");
        long rejected = teamOnboardingRequestRepository.countByStatus("REJECTED");
        return TeamOnboardingCountsDTO.builder()
                .applied(applied)
                .approved(approved)
                .rejected(rejected)
                .total(applied + approved + rejected)
                .build();
    }

    // ─── K.2 registration counts (issue #815) ───

    /**
     * Folds the grouped {@code event × division} count rows from the
     * repository into the nested {@link RegistrationCountsDTO} shape the
     * frontend consumes.
     */
    private RegistrationCountsDTO computeRegistrationCounts() {
        var rows = eventRegistrationRepository.countByEventAndDivision();
        var byEventId = new LinkedHashMap<Long, RegistrationCountsDTO.EventBucket>();
        long total = 0;

        for (Object[] row : rows) {
            Long eventId = (Long) row[0];
            String eventName = (String) row[1];
            Long divisionId = (Long) row[2];
            String divisionName = (String) row[3];
            long count = ((Number) row[4]).longValue();
            total += count;

            var bucket = byEventId.computeIfAbsent(eventId, k ->
                    RegistrationCountsDTO.EventBucket.builder()
                            .eventId(eventId)
                            .eventName(eventName)
                            .count(0)
                            .byDivision(new ArrayList<>())
                            .build());
            bucket.setCount(bucket.getCount() + count);
            bucket.getByDivision().add(RegistrationCountsDTO.DivisionBucket.builder()
                    .divisionId(divisionId)
                    .divisionName(divisionName)
                    .count(count)
                    .build());
        }

        return RegistrationCountsDTO.builder()
                .total(total)
                .byEvent(new ArrayList<>(byEventId.values()))
                .build();
    }
}
