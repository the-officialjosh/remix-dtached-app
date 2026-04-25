package com.dtached.checkin.api.controller;

import com.dtached.auth.application.service.UserService;
import com.dtached.auth.domain.entity.User;
import com.dtached.checkin.api.request.IssueQrRequest;
import com.dtached.checkin.api.request.RevokeQrRequest;
import com.dtached.checkin.api.response.CheckinVerifyResponse;
import com.dtached.checkin.api.response.QrIssueResponse;
import com.dtached.checkin.api.response.RevokeQrResponse;
import com.dtached.checkin.application.service.CheckinService;
import com.dtached.checkin.application.service.QrTokenRevocationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Event check-in endpoints (issue #779 H.1 + revocation in #795 H.2).
 *
 * <ul>
 *   <li>{@code POST /api/checkin/issue} — ADMIN/STAFF issues (or rotates) a QR
 *     for a player-event registration.</li>
 *   <li>{@code GET /api/checkin/verify?token=...} — public pre-flight used by
 *     the gate scanner UI to show player/expiry info before the operator
 *     commits the redemption. Returns HTTP 410 when the token has been
 *     individually revoked.</li>
 *   <li>{@code POST /api/checkin/redeem?token=...} — ADMIN/STAFF marks the QR
 *     redeemed. Idempotent; returns {@code alreadyRedeemed=true} on re-scan.</li>
 *   <li>{@code POST /api/checkin/revoke/{qrId}} — ADMIN/STAFF soft-revokes an
 *     individual QR without deleting the row.</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/checkin")
@RequiredArgsConstructor
@Slf4j
public class CheckinController {

    private final CheckinService checkinService;
    private final QrTokenRevocationService revocationService;
    private final UserService userService;

    @PostMapping("/issue")
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public ResponseEntity<QrIssueResponse> issue(@Valid @RequestBody IssueQrRequest request) {
        return ResponseEntity.ok(checkinService.issue(request.getRegistrationId()));
    }

    @GetMapping("/verify")
    public ResponseEntity<CheckinVerifyResponse> verify(@RequestParam("token") String token) {
        CheckinVerifyResponse response = checkinService.verify(token);
        if (response.getQrId() != null && revocationService.isRevoked(response.getQrId())) {
            CheckinVerifyResponse revoked = CheckinVerifyResponse.builder()
                    .qrId(response.getQrId())
                    .registrationId(response.getRegistrationId())
                    .issuedAt(response.getIssuedAt())
                    .expiresAt(response.getExpiresAt())
                    .alreadyRedeemed(response.isAlreadyRedeemed())
                    .redeemedAt(response.getRedeemedAt())
                    .valid(Boolean.FALSE)
                    .reason("TOKEN_REVOKED")
                    .build();
            return ResponseEntity.status(HttpStatus.GONE).body(revoked);
        }
        return ResponseEntity.ok(response);
    }

    @PostMapping("/redeem")
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public ResponseEntity<CheckinVerifyResponse> redeem(@RequestParam("token") String token) {
        return ResponseEntity.ok(checkinService.redeem(token));
    }

    @PostMapping("/revoke/{qrId}")
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public ResponseEntity<RevokeQrResponse> revoke(@PathVariable Long qrId,
                                                   @Valid @RequestBody RevokeQrRequest request,
                                                   Authentication authentication) {
        Long userId = null;
        if (authentication != null && authentication.getName() != null) {
            User u = userService.findByEmail(authentication.getName());
            userId = u != null ? u.getId() : null;
        }
        revocationService.revoke(qrId, userId, request.getReason());
        return ResponseEntity.ok(RevokeQrResponse.builder()
                .revoked(true)
                .qrId(qrId)
                .revokedAt(revocationService.revokedAt(qrId))
                .build());
    }
}
