package com.dtached.dtached.controller;

import com.dtached.dtached.model.User;
import com.dtached.dtached.repository.UserRepository;
import com.dtached.dtached.service.AdminEmailService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/email")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminEmailController {

    private final AdminEmailService adminEmailService;
    private final UserRepository userRepository;

    @GetMapping("/preview/{type}")
    public ResponseEntity<Map<String, Object>> previewBulkEmail(@PathVariable String type) {
        return ResponseEntity.ok(adminEmailService.previewBulkEmail(type));
    }

    @PostMapping("/bulk")
    public ResponseEntity<Map<String, Object>> sendBulkEmail(
            @RequestBody Map<String, String> body,
            Authentication auth
    ) {
        Long adminUserId = resolveAdminId(auth);
        String type = body.get("type");
        return ResponseEntity.ok(adminEmailService.sendBulkEmail(type, adminUserId));
    }

    @PostMapping("/custom")
    @SuppressWarnings("unchecked")
    public ResponseEntity<Map<String, Object>> sendCustomEmail(
            @RequestBody Map<String, Object> body,
            Authentication auth
    ) {
        Long adminUserId = resolveAdminId(auth);
        String subject = (String) body.get("subject");
        String emailBody = (String) body.get("body");
        String recipientGroup = (String) body.get("recipientGroup");
        List<Long> userIds = null;

        Object rawIds = body.get("userIds");
        if (rawIds instanceof List<?> rawList) {
            userIds = rawList.stream()
                    .map(id -> {
                        if (id instanceof Number n) return n.longValue();
                        return Long.parseLong(id.toString());
                    })
                    .toList();
        }

        return ResponseEntity.ok(
                adminEmailService.sendCustomEmail(subject, emailBody, recipientGroup, userIds, adminUserId));
    }

    @PostMapping("/individual")
    public ResponseEntity<Map<String, Object>> sendIndividualEmail(
            @RequestBody Map<String, Object> body,
            Authentication auth
    ) {
        Long adminUserId = resolveAdminId(auth);

        Object rawUserId = body.get("userId");
        Long userId = rawUserId instanceof Number n ? n.longValue() : Long.parseLong(rawUserId.toString());
        String subject = (String) body.get("subject");
        String emailBody = (String) body.get("body");

        return ResponseEntity.ok(
                adminEmailService.sendIndividualEmail(userId, subject, emailBody, adminUserId));
    }

    @GetMapping("/history")
    public ResponseEntity<?> getEmailHistory(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(adminEmailService.getEmailHistory(page, size));
    }

    private Long resolveAdminId(Authentication auth) {
        User user = userRepository.findByEmail(auth.getName())
                .orElseThrow(() -> new RuntimeException("Admin user not found"));
        return user.getId();
    }
}
