package com.dtached.admin.api.controller;

import com.dtached.admin.api.request.SendBulkEmailRequest;
import com.dtached.admin.api.request.SendCustomEmailRequest;
import com.dtached.admin.api.request.SendIndividualEmailRequest;
import com.dtached.admin.application.service.AdminEmailService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/email")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminEmailController {

    private final AdminEmailService adminEmailService;

    @GetMapping("/preview/{type}")
    public ResponseEntity<Map<String, Object>> previewBulkEmail(@PathVariable String type) {
        return ResponseEntity.ok(adminEmailService.previewBulkEmail(type));
    }

    @PostMapping("/bulk")
    public ResponseEntity<Map<String, Object>> sendBulkEmail(
            @Valid @RequestBody SendBulkEmailRequest data,
            Authentication auth
    ) {
        Long adminUserId = adminEmailService.resolveAdminId(auth.getName());
        return ResponseEntity.ok(adminEmailService.sendBulkEmail(data.getType(), adminUserId));
    }

    @PostMapping("/custom")
    public ResponseEntity<Map<String, Object>> sendCustomEmail(
            @Valid @RequestBody SendCustomEmailRequest data,
            Authentication auth
    ) {
        Long adminUserId = adminEmailService.resolveAdminId(auth.getName());
        return ResponseEntity.ok(adminEmailService.sendCustomEmail(
                data.getSubject(), data.getBody(), data.getRecipientGroup(), data.getUserIds(), adminUserId));
    }

    @PostMapping("/individual")
    public ResponseEntity<Map<String, Object>> sendIndividualEmail(
            @Valid @RequestBody SendIndividualEmailRequest data,
            Authentication auth
    ) {
        Long adminUserId = adminEmailService.resolveAdminId(auth.getName());
        return ResponseEntity.ok(adminEmailService.sendIndividualEmail(
                data.getUserId(), data.getSubject(), data.getBody(), adminUserId));
    }

    @GetMapping("/history")
    public ResponseEntity<?> getEmailHistory(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(adminEmailService.getEmailHistory(page, size));
    }
}
