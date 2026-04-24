package com.dtached.admin.application.service;

import com.dtached.admin.api.response.OperationsOverviewDTO;
import com.dtached.admin.api.response.RegistrationCountsDTO;
import com.dtached.admin.api.response.RosterCompletionDTO;
import com.dtached.admin.api.response.TeamOnboardingCountsDTO;
import com.dtached.audit.api.response.RosterMovementDTO;
import com.dtached.team.api.response.TeamRequestDTO;
import com.dtached.platform.domain.entity.PlatformSetting;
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
