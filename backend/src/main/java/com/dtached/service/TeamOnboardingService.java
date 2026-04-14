package com.dtached.service;

import com.dtached.dto.OnboardingResultDTO;
import com.dtached.dto.TeamOnboardingDTO;
import com.dtached.events.TeamProvisioned;
import com.dtached.model.*;
import com.dtached.model.enums.TeamStaffRole;
import com.dtached.model.enums.UserRole;
import com.dtached.repository.*;
import com.dtached.util.TagGenerator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Orchestrates team onboarding.
 *
 * <p>Per RFC B1 (#328), {@link #provisionTeam(TeamOnboardingDTO)} now performs
 * only the core invariant writes (team + coach user + default division + head-
 * coach staff row) and publishes a {@link TeamProvisioned} event. Audit,
 * coach welcome email, and in-app notification are handled by listeners in
 * {@code com.dtached.events.listener} under the right transactional phase.
 *
 * <p>The legacy helpers ({@code resendProvisioningEmail}, {@code submitRequest},
 * staff-management methods) still call {@link EmailService} / {@link AuditService}
 * directly because they are narrow, user-initiated ops, not transactional
 * orchestrations — keeping them inline avoids spurious events and preserves
 * their synchronous error surface.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TeamOnboardingService {

    private final TeamRepository teamRepository;
    private final UserRepository userRepository;
    private final TeamStaffRepository teamStaffRepository;
    private final TeamOnboardingRequestRepository onboardingRequestRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final AuditService auditService;
    private final MembershipService membershipService;
    private final ApplicationEventPublisher events;

    private static final String TEMP_PASSWORD_CHARS = "ABCDEFGHJKMNPQRSTUVWXYZabcdefghjkmnpqrstuvwxyz23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    // ─── Admin: Provision a new team ───
    // Only requires: team name, city, coach email.
    // Creates team + coach user account + HEAD_COACH staff link.

    @Transactional
    public OnboardingResultDTO provisionTeam(TeamOnboardingDTO dto) {
        if (dto.getTeamName() == null || dto.getTeamName().isBlank()) {
            throw new IllegalArgumentException("Team name is required");
        }
        if (dto.getCoachEmail() == null || dto.getCoachEmail().isBlank()) {
            throw new IllegalArgumentException("Coach email is required");
        }

        // Guard against duplicate team names
        String trimmedName = dto.getTeamName().trim();
        if (teamRepository.existsByNameIgnoreCase(trimmedName)) {
            throw new IllegalArgumentException("A team with the name '" + trimmedName + "' already exists");
        }

        String coachEmail = dto.getCoachEmail().toLowerCase().trim();

        // Check if coach already has an account
        User coachUser;
        String coachTempPassword = null;
        boolean existingUser = userRepository.existsByEmail(coachEmail);

        if (existingUser) {
            // Existing user — link them to the new team without creating a new account
            coachUser = userRepository.findByEmail(coachEmail)
                    .orElseThrow(() -> new RuntimeException("User not found"));
            // Upgrade role to COACH if they're only a PLAYER
            if (coachUser.getRole() == UserRole.PLAYER) {
                coachUser.setRole(UserRole.COACH);
                userRepository.save(coachUser);
            }
        } else {
            // New user — create account with temp password
            coachTempPassword = generateTempPassword();
            // Extract first/last name from coachName if provided
            String coachFirstName = "Coach";
            String coachLastName = "";
            if (dto.getCoachName() != null && !dto.getCoachName().isBlank()) {
                String[] parts = dto.getCoachName().trim().split("\\s+", 2);
                coachFirstName = parts[0];
                coachLastName = parts.length > 1 ? parts[1] : "";
            }
            coachUser = userRepository.save(User.builder()
                    .email(coachEmail)
                    .passwordHash(passwordEncoder.encode(coachTempPassword))
                    .firstName(coachFirstName)
                    .lastName(coachLastName)
                    .role(UserRole.COACH)
                    .emailConfirmed(true)
                    .mustResetPassword(true)
                    .build());
        }

        // Generate team tag (uppercase)
        String teamTag = ("DTX-" + TagGenerator.generate().substring(0, 6)).toUpperCase();

        Team team = teamRepository.save(Team.builder()
                .name(trimmedName)
                .type("7v7")
                .city(dto.getCity() != null ? dto.getCity().trim() : null)
                .provinceState(dto.getProvinceState() != null ? dto.getProvinceState().trim() : null)
                .teamTag(teamTag)
                .status("APPROVED")
                .build());

        // Create default division for the new team
        TeamDivision defaultDivision = membershipService.createDivision(team.getId(), "Elite", null);
        String divisionInviteCode = defaultDivision.getPlayerInviteCode();

        // Link coach as HEAD_COACH
        teamStaffRepository.save(TeamStaff.builder()
                .user(coachUser)
                .team(team)
                .role(TeamStaffRole.HEAD_COACH)
                .build());

        log.info("✅ TEAM PROVISIONED: {} | Tag: {} | Division Invite: {} | Coach: {}",
                team.getName(), teamTag, divisionInviteCode, coachEmail);

        // RFC B1: fanout (audit, email, notification) is handled by listeners
        // under com.dtached.events.listener. Audit runs in this transaction; the
        // email + in-app notification run AFTER_COMMIT on the notificationExecutor.
        events.publishEvent(TeamProvisioned.of(
                team.getId(),
                team.getName(),
                teamTag,
                team.getCity(),
                coachUser.getId(),
                coachEmail,
                coachTempPassword,
                divisionInviteCode));

        return OnboardingResultDTO.builder()
                .teamId(team.getId())
                .teamName(team.getName())
                .teamTag(teamTag)
                .divisionInviteCode(divisionInviteCode)
                .coachEmail(coachEmail)
                .coachTempPassword(coachTempPassword) // null if existing user
                .build();
    }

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

    // ─── Helpers ───

    private String generateTempPassword() {
        StringBuilder sb = new StringBuilder(12);
        for (int i = 0; i < 12; i++) {
            sb.append(TEMP_PASSWORD_CHARS.charAt(RANDOM.nextInt(TEMP_PASSWORD_CHARS.length())));
        }
        return sb.toString();
    }
}
