package com.dtached.checkin.api.controller;

import com.dtached.checkin.api.request.IssueQrRequest;
import com.dtached.checkin.api.response.CheckinVerifyResponse;
import com.dtached.checkin.api.response.QrIssueResponse;
import com.dtached.checkin.application.service.CheckinService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Event check-in endpoints (issue #779 H.1).
 *
 * <ul>
 *   <li>{@code POST /api/checkin/issue} — ADMIN/STAFF issues (or rotates) a QR
 *     for a player-event registration.</li>
 *   <li>{@code GET /api/checkin/verify?token=...} — public pre-flight used by
 *     the gate scanner UI to show player/expiry info before the operator
 *     commits the redemption.</li>
 *   <li>{@code POST /api/checkin/redeem?token=...} — ADMIN/STAFF marks the QR
 *     redeemed. Idempotent; returns {@code alreadyRedeemed=true} on re-scan.</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/checkin")
@RequiredArgsConstructor
public class CheckinController {

    private final CheckinService checkinService;

    @PostMapping("/issue")
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public ResponseEntity<QrIssueResponse> issue(@Valid @RequestBody IssueQrRequest request) {
        return ResponseEntity.ok(checkinService.issue(request.getRegistrationId()));
    }

    @GetMapping("/verify")
    public ResponseEntity<CheckinVerifyResponse> verify(@RequestParam("token") String token) {
        return ResponseEntity.ok(checkinService.verify(token));
    }

    @PostMapping("/redeem")
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public ResponseEntity<CheckinVerifyResponse> redeem(@RequestParam("token") String token) {
        return ResponseEntity.ok(checkinService.redeem(token));
    }
}
