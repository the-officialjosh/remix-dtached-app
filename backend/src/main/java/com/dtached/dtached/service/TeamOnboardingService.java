package com.dtached.dtached.service;

import com.dtached.dtached.dto.OnboardingResultDTO;
import com.dtached.dtached.dto.TeamOnboardingDTO;
import com.dtached.dtached.model.*;
import com.dtached.dtached.model.enums.TeamStaffRole;
import com.dtached.dtached.model.enums.UserRole;
import com.dtached.dtached.repository.*;
import com.dtached.dtached.util.TagGenerator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class TeamOnboardingService {

    private final TeamRepository teamRepository;
    private final UserRepository userRepository;
    private final TeamStaffRepository teamStaffRepository;
    private final TeamOnboardingRequestRepository onboardingRequestRepository;
    private final PasswordEncoder passwordEncoder;
    private final NotificationService notificationService;
    private final EmailService emailService;
    private final AuditService auditService;
    private final MembershipService membershipService;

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
            coachUser = userRepository.save(User.builder()
                    .email(coachEmail)
                    .passwordHash(passwordEncoder.encode(coachTempPassword))
                    .firstName("Coach")
                    .lastName("")
                    .role(UserRole.COACH)
                    .emailConfirmed(true)
                    .mustResetPassword(true)
                    .build());
        }

        // Generate team tag (uppercase) and player invite code
        String teamTag = ("DTX-" + TagGenerator.generate().substring(0, 6)).toUpperCase();
        String inviteCode = (trimmedName.substring(0, Math.min(4, trimmedName.length())).toUpperCase()
                + "-" + TagGenerator.generate().substring(0, 4)).toUpperCase();

        Team team = teamRepository.save(Team.builder()
                .name(trimmedName)
                .type("7v7")
                .city(dto.getCity() != null ? dto.getCity().trim() : null)
                .provinceState(dto.getProvinceState() != null ? dto.getProvinceState().trim() : null)
                .teamTag(teamTag)
                .inviteCode(inviteCode)
                .status("APPROVED")
                .build());

        // Create default division for the new team
        membershipService.createDivision(team.getId(), "Elite", null);

        // Link coach as HEAD_COACH
        teamStaffRepository.save(TeamStaff.builder()
                .user(coachUser)
                .team(team)
                .role(TeamStaffRole.HEAD_COACH)
                .build());

        log.info("✅ TEAM PROVISIONED: {} | Tag: {} | Invite: {} | Coach: {}",
                team.getName(), teamTag, inviteCode, coachEmail);
        auditService.logAction("TEAMS", team.getId(), "PROVISION", null, null,
                "Provisioned team: " + team.getName() + " for coach: " + coachEmail);

        // Send email to coach with credentials (logs if mail disabled)
        emailService.sendTeamProvisioningEmail(coachEmail, team.getName(), teamTag, coachTempPassword);

        // Also send in-app notification
        notificationService.send(coachUser.getId(), "TEAM_PROVISIONED",
                "You are the Head Coach of " + team.getName(),
                "Team Tag: " + teamTag + " | Manage player invite codes in the Divisions tab.",
                null);

        return OnboardingResultDTO.builder()
                .teamId(team.getId())
                .teamName(team.getName())
                .teamTag(teamTag)
                .inviteCode(inviteCode)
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
        Team team = teamRepository.findByTeamTag(teamTag.toUpperCase().trim())
                .orElseThrow(() -> new IllegalArgumentException("Invalid team tag"));

        if (!"APPROVED".equals(team.getStatus())) {
            throw new IllegalArgumentException("This team is not active");
        }

        // Check if user already belongs to this team
        Optional<TeamStaff> existing = teamStaffRepository.findByUserIdAndTeamId(user.getId(), team.getId());
        if (existing.isPresent()) {
            throw new IllegalArgumentException("You are already a member of this team");
        }

        // Determine role: if team has no staff → HEAD_COACH, otherwise → ASSISTANT_COACH
        List<TeamStaff> currentStaff = teamStaffRepository.findByTeamId(team.getId());
        TeamStaffRole assignedRole = currentStaff.isEmpty()
                ? TeamStaffRole.HEAD_COACH
                : TeamStaffRole.ASSISTANT_COACH;

        // Ensure user's platform role is at least COACH
        if (user.getRole() == UserRole.PLAYER || user.getRole() == null) {
            user.setRole(UserRole.COACH);
            userRepository.save(user);
        }

        TeamStaff staff = teamStaffRepository.save(TeamStaff.builder()
                .user(user)
                .team(team)
                .role(assignedRole)
                .build());

        log.info("✅ USER JOINED TEAM: {} → {} as {}", user.getEmail(), team.getName(), assignedRole);
        auditService.logAction("TEAMS", team.getId(), "JOIN", user.getId(), null,
                user.getEmail() + " joined team " + team.getName() + " as " + assignedRole);

        // Notify head coach that someone joined
        if (assignedRole != TeamStaffRole.HEAD_COACH) {
            currentStaff.stream()
                    .filter(s -> s.getRole() == TeamStaffRole.HEAD_COACH)
                    .findFirst()
                    .ifPresent(hc -> notificationService.send(
                            hc.getUser().getId(), "TEAM_JOIN",
                            user.getFirstName() + " joined your team",
                            user.getEmail() + " joined " + team.getName() + " as " + assignedRole.name().replace('_', ' '),
                            null));
        }

        return staff;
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
