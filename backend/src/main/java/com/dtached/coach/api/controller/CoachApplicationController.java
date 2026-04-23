package com.dtached.coach.api.controller;

import com.dtached.coach.api.request.RejectCoachApplicationRequest;
import com.dtached.coach.api.request.SubmitCoachApplicationRequest;
import com.dtached.coach.domain.entity.CoachApplication;
import com.dtached.coach.application.service.CoachApplicationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
public class CoachApplicationController {

    private final CoachApplicationService applicationService;

    /**
     * Submit a new coach/team-manager application.
     */
    @PostMapping("/api/coach-applications")
    public ResponseEntity<?> submitApplication(
            Authentication auth,
            @Valid @RequestBody SubmitCoachApplicationRequest form
    ) {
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
     * Rate limiting handled by RateLimitFilter.
     */
    @PostMapping("/api/coach-applications/public")
    public ResponseEntity<?> submitPublicApplication(
            @Valid @RequestBody SubmitCoachApplicationRequest form
    ) {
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
     * Admin: approve an application AND auto-provision the team.
     * Creates team + coach account (with temp password if needed) + sends email.
     */
    @PutMapping("/api/admin/coach-applications/{id}/approve-provision")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> approveAndProvision(@PathVariable Long id) {
        return ResponseEntity.ok(applicationService.approveAndProvision(id));
    }

    /**
     * Admin: reject an application.
     */
    @PutMapping("/api/admin/coach-applications/{id}/reject")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> rejectApplication(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) RejectCoachApplicationRequest data
    ) {
        String notes = data != null ? data.getNotes() : null;
        CoachApplication app = applicationService.reject(id, notes);
        return ResponseEntity.ok(Map.of("message", "Application rejected", "id", app.getId()));
    }

    /**
     * Admin: archive an application.
     */
    @PutMapping("/api/admin/coach-applications/{id}/archive")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> archiveApplication(@PathVariable Long id) {
        CoachApplication app = applicationService.archive(id);
        return ResponseEntity.ok(Map.of("message", "Application archived", "id", app.getId()));
    }

    /**
     * Admin: reconsider a rejected/archived application — resets to pending.
     */
    @PutMapping("/api/admin/coach-applications/{id}/reconsider")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> reconsiderApplication(@PathVariable Long id) {
        CoachApplication app = applicationService.reconsider(id);
        return ResponseEntity.ok(Map.of("message", "Application reconsidered", "id", app.getId()));
    }
}
