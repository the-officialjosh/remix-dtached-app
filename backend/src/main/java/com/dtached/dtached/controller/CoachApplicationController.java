package com.dtached.dtached.controller;

import com.dtached.dtached.model.CoachApplication;
import com.dtached.dtached.service.CoachApplicationService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

@RestController
@RequiredArgsConstructor
public class CoachApplicationController {

    private final CoachApplicationService applicationService;

    // ─── Rate limiting: max 3 submissions per 10 minutes per IP ───
    private static final int MAX_SUBMISSIONS = 3;
    private static final long WINDOW_SECONDS = 600; // 10 minutes
    private final ConcurrentHashMap<String, CopyOnWriteArrayList<Instant>> rateLimitMap = new ConcurrentHashMap<>();

    private boolean isRateLimited(String ip) {
        var timestamps = rateLimitMap.computeIfAbsent(ip, k -> new CopyOnWriteArrayList<>());
        Instant cutoff = Instant.now().minusSeconds(WINDOW_SECONDS);
        timestamps.removeIf(t -> t.isBefore(cutoff));
        if (timestamps.size() >= MAX_SUBMISSIONS) return true;
        timestamps.add(Instant.now());
        return false;
    }

    private String getClientIp(HttpServletRequest request) {
        String xff = request.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) return xff.split(",")[0].trim();
        return request.getRemoteAddr();
    }

    /**
     * Submit a new coach/team-manager application.
     */
    @PostMapping("/api/coach-applications")
    public ResponseEntity<?> submitApplication(Authentication auth, @RequestBody Map<String, String> form) {
        try {
            CoachApplication app = applicationService.submit(auth.getName(), form);
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(Map.of("message", "Application submitted", "id", app.getId()));
        } catch (IllegalStateException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * Public submission — no authentication required (Contact page forms).
     * Rate limited: max 3 per 10 minutes per IP.
     */
    @PostMapping("/api/coach-applications/public")
    public ResponseEntity<?> submitPublicApplication(@RequestBody Map<String, String> form, HttpServletRequest request) {
        String ip = getClientIp(request);
        if (isRateLimited(ip)) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body(Map.of("error", "Too many submissions. Please try again later."));
        }
        try {
            CoachApplication app = applicationService.submitPublic(form);
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(Map.of("message", "Submission received", "id", app.getId()));
        } catch (IllegalStateException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * Check own application status.
     */
    @GetMapping("/api/coach-applications/me")
    public ResponseEntity<?> getMyApplication(Authentication auth) {
        return ResponseEntity.ok(applicationService.getMyApplication(auth.getName()));
    }

    /**
     * Admin: list all applications.
     */
    @GetMapping("/api/admin/coach-applications")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<CoachApplication>> getAllApplications() {
        return ResponseEntity.ok(applicationService.getAllApplications());
    }

    /**
     * Admin: approve an application.
     */
    @PutMapping("/api/admin/coach-applications/{id}/approve")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> approveApplication(@PathVariable Long id) {
        CoachApplication app = applicationService.approve(id);
        return ResponseEntity.ok(Map.of("message", "Application approved", "id", app.getId()));
    }

    /**
     * Admin: reject an application.
     */
    @PutMapping("/api/admin/coach-applications/{id}/reject")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> rejectApplication(@PathVariable Long id, @RequestBody(required = false) Map<String, String> body) {
        String notes = body != null ? body.get("notes") : null;
        CoachApplication app = applicationService.reject(id, notes);
        return ResponseEntity.ok(Map.of("message", "Application rejected", "id", app.getId()));
    }
}
