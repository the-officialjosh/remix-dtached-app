package com.dtached.admin.application.service;

import com.dtached.admin.api.response.OperationsOverviewDTO;
import com.dtached.audit.api.response.RosterMovementDTO;
import com.dtached.team.api.response.TeamRequestDTO;
import com.dtached.platform.domain.entity.PlatformSetting;
import com.dtached.platform.infrastructure.repository.PlatformSettingRepository;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.audit.infrastructure.repository.RosterMovementRepository;
import com.dtached.team.infrastructure.repository.TeamRequestRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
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
        return OperationsOverviewDTO.builder().build();
    }
}
