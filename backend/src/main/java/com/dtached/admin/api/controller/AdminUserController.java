package com.dtached.admin.api.controller;

import com.dtached.admin.api.response.AdminUserDetailDTO;
import com.dtached.auth.infrastructure.jwt.DtachedJwtEncoder;
import com.dtached.shared.domain.enums.UserRole;
import com.dtached.admin.application.service.AdminUserService;
import com.dtached.audit.application.service.AuditService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.Map;
import com.dtached.auth.domain.entity.User;

@RestController
@RequestMapping("/api/admin/users")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminUserController {

    private final AdminUserService adminUserService;
    private final DtachedJwtEncoder jwtEncoder;
    private final AuditService auditService;

    @Value("${app.jwt.impersonation-expiration-ms:1800000}")
    private long impersonationExpirationMs;

    @GetMapping
    public ResponseEntity<?> getAllUsers(
            @RequestParam(required = false) String role,
            @RequestParam(required = false) String search
    ) {
        return ResponseEntity.ok(adminUserService.searchUsers(role, search));
    }

    @GetMapping("/{userId}")
    public ResponseEntity<AdminUserDetailDTO> getUserDetail(@PathVariable Long userId) {
        return ResponseEntity.ok(adminUserService.getUserDetail(userId));
    }

    @PutMapping("/{userId}")
    public ResponseEntity<AdminUserDetailDTO> updateUser(
            @PathVariable Long userId,
            @RequestBody Map<String, String> body
    ) {
        return ResponseEntity.ok(adminUserService.updateUser(userId, body));
    }

    @PutMapping("/{userId}/activate")
    public ResponseEntity<?> activateUser(@PathVariable Long userId) {
        adminUserService.activateUser(userId);
        return ResponseEntity.ok(Map.of("message", "User activated"));
    }

    @PutMapping("/{userId}/deactivate")
    public ResponseEntity<?> deactivateUser(@PathVariable Long userId) {
        adminUserService.deactivateUser(userId);
        return ResponseEntity.ok(Map.of("message", "User deactivated"));
    }

    @DeleteMapping("/{userId}")
    public ResponseEntity<Void> deleteUser(@PathVariable Long userId) {
        adminUserService.deleteUser(userId);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{userId}/role")
    public ResponseEntity<?> changeUserRole(
            @PathVariable Long userId,
            @RequestBody Map<String, String> body
    ) {
        String roleStr = body.get("role");
        if (roleStr == null || roleStr.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Role is required"));
        }
        try {
            var newRole = UserRole.valueOf(roleStr);
            adminUserService.changeUserRole(userId, newRole);
            return ResponseEntity.ok(Map.of("message", "Role updated to " + newRole));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", "Invalid role: " + roleStr));
        }
    }

    @PutMapping("/{userId}/reset-password")
    public ResponseEntity<?> adminResetPassword(
            @PathVariable Long userId,
            @RequestBody Map<String, String> body
    ) {
        String tempPassword = body.get("tempPassword");
        if (tempPassword == null || tempPassword.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Temporary password is required"));
        }
        try {
            adminUserService.adminResetUserPassword(userId, tempPassword);
            return ResponseEntity.ok(Map.of("message", "Password reset. User must change it on next login."));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @PostMapping("/{userId}/impersonate")
    public ResponseEntity<?> impersonateUser(@PathVariable Long userId, Authentication auth) {
        var target = adminUserService.findUserForImpersonation(userId);
        if (target.getRole() == UserRole.ADMIN) {
            return ResponseEntity.badRequest().body(Map.of("message", "Cannot impersonate another admin"));
        }
        String token = jwtEncoder.issueImpersonationToken(target, auth.getName());
        Instant expiresAt = Instant.now().plusMillis(impersonationExpirationMs);
        auditService.logAction("USERS", target.getId(), "IMPERSONATE", null, null,
                "Admin " + auth.getName() + " impersonated user " + target.getEmail()
                + " (expires at " + expiresAt + ")");
        return ResponseEntity.ok(Map.of(
                "token", token,
                "email", target.getEmail(),
                "role", target.getRole().name(),
                "firstName", target.getFirstName() != null ? target.getFirstName() : "",
                "lastName", target.getLastName() != null ? target.getLastName() : ""
        ));
    }
}
