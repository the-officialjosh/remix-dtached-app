package com.dtached.admin.application.service;


import com.dtached.audit.application.service.AuditService;
import com.dtached.admin.api.response.AdminUserDTO;
import com.dtached.admin.api.response.AdminUserDetailDTO;
import com.dtached.auth.infrastructure.mapper.UserMapper;
import com.dtached.auth.domain.entity.User;
import com.dtached.shared.domain.enums.UserRole;
import com.dtached.notification.port.EmailLogPort;
import com.dtached.notification.port.EmailPort;
import com.dtached.player.application.service.PlayerCrudService;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.team.infrastructure.repository.TeamStaffRepository;
import com.dtached.auth.infrastructure.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import com.dtached.admin.api.request.UpdateAdminUserRequest;
import com.dtached.team.domain.entity.Team;
import com.dtached.player.domain.entity.Player;

@Service
@RequiredArgsConstructor
@Slf4j
public class AdminUserService {

    private final UserRepository userRepository;
    private final PlayerRepository playerRepository;
    private final TeamStaffRepository teamStaffRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;
    private final UserMapper userMapper;
    private final PlayerCrudService playerCrudService;
    private final EmailPort emailPort;
    private final EmailLogPort emailLogPort;

    private static final String STAFF_ONBOARDING_SUBJECT = "Staff Access Granted — Dtached";

    @Transactional
    public void deleteUser(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));
        String email = user.getEmail();
        // Remove staff relationships
        teamStaffRepository.findByUserId(userId).forEach(teamStaffRepository::delete);
        // Remove player profile if linked
        playerRepository.findByUser(user).ifPresent(playerRepository::delete);
        userRepository.delete(user);
        auditService.logAction("USERS", userId, "DELETE", null, null,
                "Admin deleted user: " + email);
        log.info("🗑️ USER DELETED: {} (id={})", email, userId);
    }

    @Transactional(readOnly = true)
    public AdminUserDetailDTO getUserDetail(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));

        // Team memberships
        var staffEntries = teamStaffRepository.findByUserId(userId);
        List<AdminUserDetailDTO.TeamMembershipDTO> teams = staffEntries.stream()
                .map(s -> AdminUserDetailDTO.TeamMembershipDTO.builder()
                        .teamId(s.getTeam().getId())
                        .teamName(s.getTeam().getName())
                        .role(s.getRole().name())
                        .build())
                .toList();

        // Player profile
        AdminUserDetailDTO.PlayerProfileDTO playerProfile = playerRepository.findByUser(user)
                .map(p -> AdminUserDetailDTO.PlayerProfileDTO.builder()
                        .playerId(p.getId())
                        .position(p.getPosition())
                        .status(p.getStatus())
                        .isVerified(p.getIsVerified())
                        .teamName(p.getTeam() != null ? p.getTeam().getName() : null)
                        .build())
                .orElse(null);

        return AdminUserDetailDTO.builder()
                .id(user.getId())
                .email(user.getEmail())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .role(user.getRole() != null ? user.getRole().name() : null)
                .isActive(user.getIsActive())
                .emailConfirmed(user.getEmailConfirmed())
                .mustResetPassword(user.getMustResetPassword())
                .userTag(user.getUserTag())
                .photoUrl(user.getPhotoUrl())
                .createdAt(user.getCreatedAt())
                .teamMemberships(teams)
                .playerProfile(playerProfile)
                .build();
    }

    @SuppressWarnings("deprecation") // intentional: detect legacy assignments before M.6 enum removal
    @Transactional
    public void changeUserRole(Long userId, UserRole newRole, Long adminUserId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));
        String oldRole = user.getRole() != null ? user.getRole().name() : "NONE";
        // M.1 / #822 — UserRole.TEAM_MANAGER was folded into COACH by V85.
        // The role dropdown no longer exposes it, but we still log a deprecation
        // warning here so any direct API call (e.g. legacy script) is auditable
        // before the enum value is removed in M.6.
        if (newRole == UserRole.TEAM_MANAGER) {
            log.warn("DEPRECATED ROLE ASSIGNMENT: TEAM_MANAGER assigned to {} (id={}) by admin={}; "
                    + "TEAM_MANAGER was folded into COACH by V85 (#838) and will be removed in M.6",
                    user.getEmail(), userId, adminUserId);
        }
        user.setRole(newRole);
        userRepository.save(user);
        if (newRole == UserRole.PLAYER) {
            playerCrudService.ensurePlayerForUser(user);
        }
        if (newRole == UserRole.STAFF && !UserRole.STAFF.name().equals(oldRole)) {
            sendStaffOnboarding(user, adminUserId);
        }
        auditService.logAction("USERS", userId, "ROLE_CHANGE", null, null,
                "Admin changed role for " + user.getEmail() + ": " + oldRole + " → " + newRole);
        log.info("✅ USER ROLE CHANGED: {} → {}", user.getEmail(), newRole);
    }

    private void sendStaffOnboarding(User user, Long adminUserId) {
        String batchId = UUID.randomUUID().toString();
        String status = "SENT";
        String errorMessage = null;
        try {
            emailPort.sendStaffOnboarding(user.getEmail(), user.getFirstName());
        } catch (Exception e) {
            status = "FAILED";
            errorMessage = e.getMessage();
            log.warn("staff onboarding email failed for {}: {}", user.getEmail(), e.getMessage());
        }
        try {
            emailLogPort.logEmail(
                    batchId,
                    "staff-onboarding",
                    user.getEmail(),
                    fullName(user),
                    user.getId(),
                    STAFF_ONBOARDING_SUBJECT,
                    status,
                    errorMessage,
                    adminUserId);
        } catch (Exception e) {
            log.warn("staff onboarding audit-log persistence failed for {}: {}",
                    user.getEmail(), e.getMessage());
        }
    }

    private static String fullName(User user) {
        String first = user.getFirstName() != null ? user.getFirstName() : "";
        String last = user.getLastName() != null ? user.getLastName() : "";
        return (first + " " + last).trim();
    }

    @Transactional
    public void adminResetUserPassword(Long userId, String tempPassword) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));
        if (tempPassword == null || tempPassword.length() < 8) {
            throw new IllegalArgumentException("Temporary password must be at least 8 characters");
        }
        user.setPasswordHash(passwordEncoder.encode(tempPassword));
        user.setMustResetPassword(true);
        userRepository.save(user);
        auditService.logAction("USERS", userId, "PASSWORD_RESET", null, null,
                "Admin reset password for: " + user.getEmail());
        log.info("🔑 ADMIN RESET PASSWORD: {} (id={})", user.getEmail(), userId);
    }

    /**
     * List users with optional role + search filter.
     */
    @Transactional(readOnly = true)
    public List<AdminUserDTO> searchUsers(String role, String search) {
        String roleStr = (role != null && !role.isBlank()) ? role : null;
        String searchTerm = (search != null && !search.isBlank()) ? search : null;
        return userMapper.toAdminUserDTOList(userRepository.searchUsers(roleStr, searchTerm));
    }

    /**
     * Update basic user name fields.
     */
    @Transactional
    public AdminUserDetailDTO updateUser(Long userId, UpdateAdminUserRequest data) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));
        if (data.getFirstName() != null && !data.getFirstName().isBlank()) {
            user.setFirstName(data.getFirstName().trim());
        }
        if (data.getLastName() != null && !data.getLastName().isBlank()) {
            user.setLastName(data.getLastName().trim());
        }
        userRepository.save(user);
        return getUserDetail(userId);
    }

    /**
     * Activate a user account.
     */
    @Transactional
    public void activateUser(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));
        user.setIsActive(true);
        userRepository.save(user);
        auditService.logAction("USERS", userId, "ACTIVATE", null, null,
                "Admin activated user: " + user.getEmail());
    }

    /**
     * Deactivate a user account.
     */
    @Transactional
    public void deactivateUser(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));
        user.setIsActive(false);
        userRepository.save(user);
        auditService.logAction("USERS", userId, "DEACTIVATE", null, null,
                "Admin deactivated user: " + user.getEmail());
    }

    /**
     * Issue an impersonation token for the given user.
     * Returns the target User entity for the controller to build the JWT.
     */
    @Transactional(readOnly = true)
    public User findUserForImpersonation(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));
    }

    /**
     * Resolve the calling admin User entity for provisioning context attribution.
     * Returns null when the principal cannot be resolved (controller @PreAuthorize
     * already guarantees an admin is authenticated).
     */
    @Transactional(readOnly = true)
    public User resolveCallingAdmin(String email) {
        if (email == null) return null;
        return userRepository.findByEmail(email).orElse(null);
    }
}
