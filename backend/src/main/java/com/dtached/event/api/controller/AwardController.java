package com.dtached.event.api.controller;

import com.dtached.event.api.request.CreateAwardRequest;
import com.dtached.event.api.response.AwardDTO;
import com.dtached.event.api.response.AwardTypeDTO;
import com.dtached.event.application.service.AwardService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST surface for tournament {@link com.dtached.event.domain.entity.Award}s.
 *
 * <p>Admin/STAFF write endpoints live under {@code /api/admin/events/{eventId}/awards};
 * authenticated reads share the same path. The {@code /api/awards/types} endpoint
 * exposes {@link com.dtached.event.domain.enums.AwardType} metadata so admin UIs
 * (E.10 / #835) and public surfaces (E.11 / #851) render labels without
 * hardcoding strings.
 *
 * <p>Public surface — list awards for a public event — sits at
 * {@code /api/public/events/{eventId}/awards} (consumed by E.12 top-performers
 * and the event detail page).
 *
 * <p>References issues #835 (E.10), #851 (E.11).
 */
@Slf4j
@RestController
@RequiredArgsConstructor
public class AwardController {

    private final AwardService awardService;

    @GetMapping("/api/admin/events/{eventId}/awards")
    @PreAuthorize("hasAnyRole('ADMIN', 'STAFF')")
    public ResponseEntity<List<AwardDTO>> listAdmin(@PathVariable Long eventId) {
        return ResponseEntity.ok(awardService.listByEvent(eventId));
    }

    @PostMapping("/api/admin/events/{eventId}/awards")
    @PreAuthorize("hasAnyRole('ADMIN', 'STAFF')")
    public ResponseEntity<AwardDTO> create(
            @PathVariable Long eventId,
            @Valid @RequestBody CreateAwardRequest request,
            Authentication authentication) {
        AwardDTO created = awardService.create(eventId, request, authentication.getName());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @DeleteMapping("/api/admin/events/{eventId}/awards/{awardId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'STAFF')")
    public ResponseEntity<Void> revoke(
            @PathVariable Long eventId,
            @PathVariable Long awardId,
            Authentication authentication) {
        awardService.revoke(eventId, awardId, authentication.getName());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/api/awards/types")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<List<AwardTypeDTO>> listTypes() {
        return ResponseEntity.ok(awardService.listAwardTypes());
    }

    @GetMapping("/api/public/events/{eventId}/awards")
    public ResponseEntity<List<AwardDTO>> listPublic(@PathVariable Long eventId) {
        return ResponseEntity.ok(awardService.listByEvent(eventId));
    }
}
