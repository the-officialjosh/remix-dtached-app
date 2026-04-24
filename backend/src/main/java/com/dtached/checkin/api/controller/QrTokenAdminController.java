package com.dtached.checkin.api.controller;

import com.dtached.auth.application.service.UserService;
import com.dtached.auth.domain.entity.User;
import com.dtached.checkin.api.response.RotateSecretResponse;
import com.dtached.checkin.api.response.SecretStatusResponse;
import com.dtached.checkin.application.service.QrTokenRotationService;
import com.dtached.checkin.application.service.QrTokenRotationService.DeprecatedSecret;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;

/**
 * Admin endpoints for QR signing-secret rotation (issue #795 H.2).
 */
@RestController
@RequestMapping("/api/admin/qr")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
@Slf4j
public class QrTokenAdminController {

    private final QrTokenRotationService rotationService;
    private final UserService userService;

    @PostMapping("/rotate-secret")
    public ResponseEntity<RotateSecretResponse> rotateSecret(Authentication authentication) {
        Long userId = null;
        if (authentication != null && authentication.getName() != null) {
            User u = userService.findByEmail(authentication.getName());
            userId = u != null ? u.getId() : null;
        }
        QrTokenRotationService.RotateResult result = rotationService.rotate(userId);
        return ResponseEntity.ok(RotateSecretResponse.builder()
                .newLabel(result.newLabel())
                .deprecatedLabel(result.deprecatedLabel())
                .gracePeriodMinutes(result.gracePeriodMinutes())
                .build());
    }

    @GetMapping("/secret-status")
    public ResponseEntity<SecretStatusResponse> secretStatus() {
        QrTokenRotationService.SecretStatus status = rotationService.status();
        List<SecretStatusResponse.DeprecatedSecretDTO> deprecated = new ArrayList<>();
        for (DeprecatedSecret d : status.deprecatedSecrets()) {
            deprecated.add(SecretStatusResponse.DeprecatedSecretDTO.builder()
                    .label(d.label())
                    .deprecatedAt(d.deprecatedAt())
                    .build());
        }
        return ResponseEntity.ok(SecretStatusResponse.builder()
                .activeLabel(status.activeLabel())
                .deprecatedSecrets(deprecated)
                .gracePeriodMinutes(status.gracePeriodMinutes())
                .build());
    }
}
