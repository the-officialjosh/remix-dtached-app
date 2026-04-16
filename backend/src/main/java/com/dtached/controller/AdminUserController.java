package com.dtached.controller;

import com.dtached.dto.AdminUserDTO;
import com.dtached.dto.AdminUserDetailDTO;
import com.dtached.auth.spring.jwt.DtachedJwtEncoder;
import com.dtached.model.enums.UserRole;
import com.dtached.repository.UserRepository;
import com.dtached.service.AdminService;
import com.dtached.service.AuditService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/users")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminUserController {

    private final AdminService adminService;
    private final UserRepository userRepository;
    private final DtachedJwtEncoder jwtEncoder;
    private final AuditService auditService;

    @Value("${app.jwt.impersonation-expiration-ms:1800000}")
    private long impersonationExpirationMs;

    @GetMapping
    public ResponseEntity<?> getAllUsers(
            @RequestParam(required = false) String role,
            @RequestParam(required = false) String search
    ) {
        String roleStr = (role != null && !role.isBlank()) ? role : null;
        String searchTerm = (search != null && !search.isBlank()) ? search : null;
        var users = userRepository.searchUsers(roleStr, searchTerm);
        return ResponseEntity.ok(users.stream().map(AdminUserDTO::from).toList());
    }

    @GetMapping("/{userId}")
    public ResponseEntity<AdminUserDetailDTO> getUserDetail(@PathVariable Long userId) {
        return ResponseEntity.ok(adminService.getUserDetail(userId));
    }

    @PutMapping("/{userId}")
    public ResponseEntity<AdminUserDetailDTO> updateUser(
            @PathVariable Long userId,
            @RequestBody Map<String, String> body
    ) {
        var user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));
        if (body.containsKey("firstName") && body.get("firstName") != null && !body.get("firstName").isBlank()) {
            user.setFirstName(body.get("firstName").trim());
        }
        if (body.containsKey("lastName") && body.get("lastName") != null && !body.get("lastName").isBlank()) {
            user.setLastName(body.get("lastName").trim());
        }
        userRepository.save(user);
        return ResponseEntity.ok(adminService.getUserDetail(userId));
    }

    @PutMapping("/{userId}/activate")
    public ResponseEntity<?> activateUser(@PathVariable Long userId) {
        var user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));
        user.setIsActive(true);
        userRepository.save(user);
        return ResponseEntity.ok(Map.of("message", "User activated"));
    }

    @PutMapping("/{userId}/deactivate")
    public ResponseEntity<?> deactivateUser(@PathVariable Long userId) {
        var user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));
        user.setIsActive(false);
        userRepository.save(user);
        return ResponseEntity.ok(Map.of("message", "User deactivated"));
    }

    @DeleteMapping("/{userId}")
    public ResponseEntity<?> deleteUser(@PathVariable Long userId) {
        adminService.deleteUser(userId);
        return ResponseEntity.ok(Map.of("message", "User deleted"));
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
            adminService.changeUserRole(userId, newRole);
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
            adminService.adminResetUserPassword(userId, tempPassword);
            return ResponseEntity.ok(Map.of("message", "Password reset. User must change it on next login."));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @PostMapping("/{userId}/impersonate")
    public ResponseEntity<?> impersonateUser(@PathVariable Long userId, Authentication auth) {
        var target = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));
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
