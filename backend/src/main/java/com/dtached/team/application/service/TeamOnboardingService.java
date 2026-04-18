package com.dtached.team.application.service;

import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamOnboardingRequest;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.auth.domain.entity.User;
import com.dtached.team.infrastructure.repository.TeamOnboardingRequestRepository;
import com.dtached.team.infrastructure.repository.TeamRepository;
import com.dtached.team.infrastructure.repository.TeamStaffRepository;
import com.dtached.shared.domain.enums.TeamStaffRole;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import com.dtached.auth.domain.entity.User;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamOnboardingRequest;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.team.infrastructure.repository.TeamOnboardingRequestRepository;
import com.dtached.team.infrastructure.repository.TeamRepository;
import com.dtached.team.infrastructure.repository.TeamStaffRepository;
import com.dtached.audit.application.service.AuditService;
import com.dtached.notification.application.service.EmailService;

/**
 * Legacy helpers for team onboarding workflows that are not the core
 * provisioning path.
 *
 * <p>Core provisioning moved to
 * {@link com.dtached.team.application.provisioning.TeamProvisioningFacade} in RFC B2 (#329).
 * What remains here is:
 * <ul>
 *   <li>{@code resendProvisioningEmail} — narrow user-initiated op,
 *       synchronous error surface preferred over an event.</li>
 *   <li>Public onboarding-request submission + rejection
 *       ({@code submitRequest}, {@code rejectRequest},
 *       {@code markRequestApproved}, read helpers) — the request is a
 *       separate model from the provisioning aggregate.</li>
 *   <li>Staff management ({@code changeStaffRole}, {@code removeStaff},
 *       {@code transferHeadCoach}, {@code getTeamStaff}) — scoped to an
 *       existing team, unrelated to provisioning.</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TeamOnboardingService {

    private final TeamRepository teamRepository;
    private final TeamStaffRepository teamStaffRepository;
    private final TeamOnboardingRequestRepository onboardingRequestRepository;
    private final EmailService emailService;
    private final AuditService auditService;

    /** Re-send the team provisioning email to the head coach (no temp password). */
    public void resendProvisioningEmail(Long teamId) {
        Team team = teamRepository.findById(teamId)
                .orElseThrow(() -> new IllegalArgumentException("Team not found"));

        // Find the HEAD_COACH for this team
        TeamStaff headCoach = teamStaffRepository.findByTeamId(teamId).stream()
                .filter(s -> s.getRole() == TeamStaffRole.HEAD_COACH)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("No head coach found for this team"));

        String coachEmail = headCoach.getUser().getEmail();
        emailService.sendTeamAddedToExistingCoach(coachEmail, team.getName(), team.getTeamTag());

        log.info("📧 RESENT provisioning email for team {} to {}", team.getName(), coachEmail);
        auditService.logAction("TEAMS", team.getId(), "RESEND_EMAIL", null, null,
                "Resent provisioning email for " + team.getName() + " to " + coachEmail);
    }

    // ─── Team Tag Join Flow ───
    // Authenticated user joins a team via team tag.
    // First joiner (if no staff exists) → HEAD_COACH.
    // Subsequent joiners → ASSISTANT_COACH (head coach can change role).

    @Transactional
    public TeamStaff joinByTeamTag(String teamTag, User user) {
        throw new UnsupportedOperationException("Team tag join is no longer supported. Use division invite codes.");
    }

    // ─── Staff Management (HEAD_COACH actions) ───

    public List<Map<String, Object>> getTeamStaff(Long teamId) {
        List<TeamStaff> staff = teamStaffRepository.findByTeamId(teamId);
        List<Map<String, Object>> result = new ArrayList<>();
        for (TeamStaff s : staff) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", s.getId());
            m.put("userId", s.getUser().getId());
            m.put("email", s.getUser().getEmail());
            m.put("firstName", s.getUser().getFirstName());
            m.put("lastName", s.getUser().getLastName());
            m.put("photoUrl", s.getUser().getPhotoUrl());
            m.put("role", s.getRole().name());
            result.add(m);
        }
        return result;
    }

    @Transactional
    public void changeStaffRole(Long staffId, TeamStaffRole newRole, User requester, Long teamId) {
        TeamStaff requesterStaff = teamStaffRepository.findByUserIdAndTeamId(requester.getId(), teamId)
                .orElseThrow(() -> new RuntimeException("You are not on this team"));
        if (requesterStaff.getRole() != TeamStaffRole.HEAD_COACH) {
            throw new RuntimeException("Only the Head Coach can change roles");
        }

        TeamStaff target = teamStaffRepository.findById(staffId)
                .orElseThrow(() -> new RuntimeException("Staff member not found"));
        if (!target.getTeam().getId().equals(teamId)) {
            throw new RuntimeException("Staff member not on this team");
        }
        if (target.getId().equals(requesterStaff.getId())) {
            throw new RuntimeException("Cannot change your own role — use transfer leadership");
        }

        target.setRole(newRole);
        teamStaffRepository.save(target);
        auditService.logAction("TEAMS", teamId, "STAFF_ROLE_CHANGE", requester.getId(), null,
                "Changed " + target.getUser().getEmail() + " to " + newRole + " on team #" + teamId);
        log.info("✅ ROLE CHANGED: {} → {} on team {}", target.getUser().getEmail(), newRole, teamId);
    }

    @Transactional
    public void removeStaff(Long staffId, User requester, Long teamId) {
        TeamStaff requesterStaff = teamStaffRepository.findByUserIdAndTeamId(requester.getId(), teamId)
                .orElseThrow(() -> new RuntimeException("You are not on this team"));
        if (requesterStaff.getRole() != TeamStaffRole.HEAD_COACH) {
            throw new RuntimeException("Only the Head Coach can remove staff");
        }

        TeamStaff target = teamStaffRepository.findById(staffId)
                .orElseThrow(() -> new RuntimeException("Staff member not found"));
        if (!target.getTeam().getId().equals(teamId)) {
            throw new RuntimeException("Staff member not on this team");
        }
        if (target.getId().equals(requesterStaff.getId())) {
            throw new RuntimeException("Cannot remove yourself");
        }

        teamStaffRepository.delete(target);
        auditService.logAction("TEAMS", teamId, "STAFF_REMOVED", requester.getId(), null,
                "Removed " + target.getUser().getEmail() + " from team #" + teamId);
        log.info("✅ STAFF REMOVED: {} from team {}", target.getUser().getEmail(), teamId);
    }

    @Transactional
    public void transferHeadCoach(Long staffId, User requester, Long teamId) {
        TeamStaff requesterStaff = teamStaffRepository.findByUserIdAndTeamId(requester.getId(), teamId)
                .orElseThrow(() -> new RuntimeException("You are not on this team"));
        if (requesterStaff.getRole() != TeamStaffRole.HEAD_COACH) {
            throw new RuntimeException("Only the Head Coach can transfer leadership");
        }

        TeamStaff target = teamStaffRepository.findById(staffId)
                .orElseThrow(() -> new RuntimeException("Staff member not found"));
        if (!target.getTeam().getId().equals(teamId)) {
            throw new RuntimeException("Staff member not on this team");
        }

        requesterStaff.setRole(TeamStaffRole.ASSISTANT_COACH);
        target.setRole(TeamStaffRole.HEAD_COACH);
        teamStaffRepository.save(requesterStaff);
        teamStaffRepository.save(target);
        auditService.logAction("TEAMS", teamId, "LEADERSHIP_TRANSFER", requester.getId(), null,
                "Head coach transferred from " + requester.getEmail() + " to " + target.getUser().getEmail());
        log.info("✅ HEAD COACH TRANSFERRED: {} → {} on team {}", requester.getEmail(), target.getUser().getEmail(), teamId);
    }

    // ─── Onboarding Requests (legacy — for public form submissions) ───

    @Transactional
    public TeamOnboardingRequest submitRequest(Map<String, String> data) {
        TeamOnboardingRequest request = TeamOnboardingRequest.builder()
                .teamName(data.getOrDefault("teamName", ""))
                .coachFirstName(data.getOrDefault("coachFirstName", ""))
                .coachLastName(data.getOrDefault("coachLastName", ""))
                .coachEmail(data.getOrDefault("coachEmail", ""))
                .coachPhone(data.get("coachPhone"))
                .city(data.get("city"))
                .provinceState(data.get("provinceState"))
                .division(data.getOrDefault("division", "Elite"))
                .type(data.getOrDefault("type", "7v7"))
                .notes(data.get("notes"))
                .eventInterest(data.get("eventInterest"))
                .requestedManagerCount(Integer.parseInt(data.getOrDefault("requestedManagerCount", "0")))
                .managerDetails(data.get("managerDetails"))
                .status("APPLIED")
                .build();

        request = onboardingRequestRepository.save(request);
        log.info("📋 TEAM ONBOARDING REQUEST submitted: {} by {}", request.getTeamName(), request.getCoachEmail());

        // Send confirmation email to the coach
        String contactName = (request.getCoachFirstName() + " " + request.getCoachLastName()).trim();
        emailService.sendTeamInterestConfirmation(request.getCoachEmail(), contactName, request.getTeamName());

        return request;
    }

    public List<TeamOnboardingRequest> getAllRequests() {
        return onboardingRequestRepository.findAllByOrderByCreatedAtDesc();
    }

    /**
     * Lookup a single onboarding request by id.
     *
     * <p>Replaces the {@code getAllRequests().stream().filter(...)} pattern
     * used by legacy admin endpoints — O(1) lookup instead of O(n).
     *
     * @throws RuntimeException when no request exists for the supplied id
     */
    public TeamOnboardingRequest findRequestById(Long requestId) {
        return onboardingRequestRepository.findById(requestId)
                .orElseThrow(() -> new RuntimeException("Onboarding request not found"));
    }

    public List<TeamOnboardingRequest> getPendingRequests() {
        return onboardingRequestRepository.findByStatus("APPLIED");
    }

    @Transactional
    public void rejectRequest(Long requestId, String adminNotes) {
        TeamOnboardingRequest request = onboardingRequestRepository.findById(requestId)
                .orElseThrow(() -> new RuntimeException("Request not found"));
        request.setStatus("REJECTED");
        request.setAdminNotes(adminNotes);
        request.setReviewedAt(LocalDateTime.now());
        onboardingRequestRepository.save(request);
        auditService.logAction("ONBOARDING_REQUESTS", requestId, "REJECT", null, null,
                "Rejected onboarding request for team: " + request.getTeamName());
        log.info("❌ ONBOARDING REQUEST REJECTED: {}", request.getTeamName());
    }

    @Transactional
    public void markRequestApproved(Long requestId, Team team) {
        TeamOnboardingRequest request = onboardingRequestRepository.findById(requestId)
                .orElseThrow(() -> new RuntimeException("Request not found"));
        request.setStatus("APPROVED");
        request.setProvisionedTeam(team);
        request.setReviewedAt(LocalDateTime.now());
        onboardingRequestRepository.save(request);
    }

}
