package com.dtached.dtached.controller;

import com.dtached.dtached.service.EventRegistrationService;
import com.dtached.dtached.service.EventService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/events")
@RequiredArgsConstructor
public class EventController {

    private final EventService eventService;
    private final EventRegistrationService eventRegistrationService;

    // ========== PUBLIC ==========

    @GetMapping("/published")
    public ResponseEntity<?> getPublishedEvents() {
        return ResponseEntity.ok(eventService.getPublishedEvents());
    }

    @GetMapping("/{eventId}")
    public ResponseEntity<?> getEvent(@PathVariable Long eventId) {
        try {
            return ResponseEntity.ok(eventService.getEvent(eventId));
        } catch (RuntimeException e) {
            return ResponseEntity.notFound().build();
        }
    }

    @GetMapping("/{eventId}/packages")
    public ResponseEntity<?> getPackages(@PathVariable Long eventId) {
        return ResponseEntity.ok(eventService.getPackages(eventId));
    }

    @GetMapping("/{eventId}/packages/team")
    public ResponseEntity<?> getTeamPackages(@PathVariable Long eventId) {
        return ResponseEntity.ok(eventService.getTeamPackages(eventId));
    }

    // ========== ADMIN: EVENTS ==========

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> getAllEvents() {
        return ResponseEntity.ok(eventService.getAllEvents());
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> createEvent(@RequestBody Map<String, Object> body) {
        return ResponseEntity.ok(eventService.createEvent(body));
    }

    @PutMapping("/{eventId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> updateEvent(@PathVariable Long eventId, @RequestBody Map<String, Object> body) {
        return ResponseEntity.ok(eventService.updateEvent(eventId, body));
    }

    @DeleteMapping("/{eventId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> deleteEvent(@PathVariable Long eventId) {
        eventService.deleteEvent(eventId);
        return ResponseEntity.ok(Map.of("message", "Event deleted"));
    }

    // ========== ADMIN: DIVISIONS ==========

    @PostMapping("/{eventId}/divisions")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> addDivision(@PathVariable Long eventId, @RequestBody Map<String, Object> body) {
        return ResponseEntity.ok(eventService.addDivision(eventId, body));
    }

    @DeleteMapping("/divisions/{divisionId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> deleteDivision(@PathVariable Long divisionId) {
        eventService.deleteDivision(divisionId);
        return ResponseEntity.ok(Map.of("message", "Division deleted"));
    }

    // ========== ADMIN: PACKAGES ==========

    @PostMapping("/{eventId}/packages")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> addPackage(@PathVariable Long eventId, @RequestBody Map<String, Object> body) {
        return ResponseEntity.ok(eventService.addPackage(eventId, body));
    }

    @DeleteMapping("/packages/{packageId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> deletePackage(@PathVariable Long packageId) {
        eventService.deletePackage(packageId);
        return ResponseEntity.ok(Map.of("message", "Package deleted"));
    }

    @PutMapping("/packages/{packageId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> updatePackage(@PathVariable Long packageId, @RequestBody Map<String, Object> body) {
        return ResponseEntity.ok(eventService.updatePackage(packageId, body));
    }

    // ========== ADMIN: FIELDS ==========

    @PostMapping("/{eventId}/fields")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> addField(@PathVariable Long eventId, @RequestBody Map<String, Object> body) {
        return ResponseEntity.ok(eventService.addField(eventId, body));
    }

    @DeleteMapping("/fields/{fieldId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> deleteField(@PathVariable Long fieldId) {
        eventService.deleteField(fieldId);
        return ResponseEntity.ok(Map.of("message", "Field deleted"));
    }

    // ========== TEAM REGISTRATION ==========

    @PostMapping("/{eventId}/register")
    public ResponseEntity<?> registerTeam(@PathVariable Long eventId, Authentication auth, @RequestBody Map<String, Object> body) {
        try {
            return ResponseEntity.ok(eventRegistrationService.registerTeam(eventId, auth.getName(), body));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @PutMapping("/{eventId}/register")
    public ResponseEntity<?> updateTeamRegistration(@PathVariable Long eventId, Authentication auth, @RequestBody Map<String, Object> body) {
        try {
            return ResponseEntity.ok(eventRegistrationService.updateTeamRegistration(eventId, auth.getName(), body));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @GetMapping("/team/{teamId}/registrations")
    public ResponseEntity<?> getTeamRegistrations(@PathVariable Long teamId, Authentication auth) {
        return ResponseEntity.ok(eventRegistrationService.getTeamRegistrations(teamId, auth.getName()));
    }

    @PutMapping("/registrations/{registrationId}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> updateRegistrationStatus(@PathVariable Long registrationId, @RequestBody Map<String, Object> body) {
        return ResponseEntity.ok(eventRegistrationService.updateRegistrationStatus(registrationId, (String) body.get("status")));
    }

    // ========== PLAYER REGISTRATION ==========

    @PostMapping("/{eventId}/register/player")
    public ResponseEntity<?> registerPlayer(@PathVariable Long eventId, Authentication auth, @RequestBody Map<String, Object> body) {
        try {
            return ResponseEntity.ok(eventRegistrationService.registerPlayer(eventId, auth.getName(), body));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @PutMapping("/player-registrations/{regId}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> updatePlayerRegStatus(@PathVariable Long regId, @RequestBody Map<String, Object> body) {
        return ResponseEntity.ok(eventRegistrationService.updatePlayerRegStatus(regId, (String) body.get("status")));
    }

    @GetMapping("/my-registrations")
    public ResponseEntity<?> getMyRegistrations(Authentication auth) {
        return ResponseEntity.ok(eventRegistrationService.getMyRegistrations(auth.getName()));
    }
}
