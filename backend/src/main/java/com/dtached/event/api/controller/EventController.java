package com.dtached.event.api.controller;

import com.dtached.event.api.request.*;
import com.dtached.registration.api.request.RegisterIndividualRequest;
import com.dtached.registration.api.request.RegisterTeamRequest;
import com.dtached.registration.api.request.UpdateRegistrationStatusRequest;
import com.dtached.event.application.service.EventService;
import com.dtached.registration.domain.value.RegistrationHandle;
import com.dtached.registration.domain.value.RegistrationIntent;
import com.dtached.registration.application.service.RegistrationService;
import com.dtached.registration.domain.value.RegistrationView;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/events")
@RequiredArgsConstructor
public class EventController {

    private final EventService eventService;
    private final RegistrationService registrationService;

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
    public ResponseEntity<?> createEvent(@Valid @RequestBody CreateEventRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(eventService.createEvent(request));
    }

    @PutMapping("/{eventId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> updateEvent(@PathVariable Long eventId, @Valid @RequestBody UpdateEventRequest request) {
        return ResponseEntity.ok(eventService.updateEvent(eventId, request));
    }

    @DeleteMapping("/{eventId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deleteEvent(@PathVariable Long eventId) {
        eventService.deleteEvent(eventId);
        return ResponseEntity.noContent().build();
    }

    // ========== ADMIN: DIVISIONS ==========

    @PostMapping("/{eventId}/divisions")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> addDivision(@PathVariable Long eventId, @Valid @RequestBody AddDivisionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(eventService.addDivision(eventId, request));
    }

    @DeleteMapping("/divisions/{divisionId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deleteDivision(@PathVariable Long divisionId) {
        eventService.deleteDivision(divisionId);
        return ResponseEntity.noContent().build();
    }

    // ========== ADMIN: PACKAGES ==========

    @PostMapping("/{eventId}/packages")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> addPackage(@PathVariable Long eventId, @Valid @RequestBody AddPackageRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(eventService.addPackage(eventId, request));
    }

    @DeleteMapping("/packages/{packageId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deletePackage(@PathVariable Long packageId) {
        eventService.deletePackage(packageId);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/packages/{packageId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> updatePackage(@PathVariable Long packageId, @Valid @RequestBody UpdatePackageRequest request) {
        return ResponseEntity.ok(eventService.updatePackage(packageId, request));
    }

    // ========== ADMIN: FIELDS ==========

    @PostMapping("/{eventId}/fields")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> addField(@PathVariable Long eventId, @Valid @RequestBody AddFieldRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(eventService.addField(eventId, request));
    }

    @DeleteMapping("/fields/{fieldId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deleteField(@PathVariable Long fieldId) {
        eventService.deleteField(fieldId);
        return ResponseEntity.noContent().build();
    }

    // ========== TEAM REGISTRATION ==========

    @PostMapping("/{eventId}/register")
    public ResponseEntity<?> registerTeam(@PathVariable Long eventId,
                                          Authentication auth,
                                          @Valid @RequestBody RegisterTeamRequest request) {
        try {
            RegistrationIntent intent = toTeamIntent(eventId, request);
            RegistrationView.TeamView view = (RegistrationView.TeamView)
                    registrationService.register(intent, auth.getName());
            return ResponseEntity.status(HttpStatus.CREATED).body(view);
        } catch (AccessDeniedException e) {
            throw e;
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @PutMapping("/{eventId}/register")
    public ResponseEntity<?> updateTeamRegistration(@PathVariable Long eventId,
                                                    Authentication auth,
                                                    @Valid @RequestBody RegisterTeamRequest request) {
        try {
            RegistrationIntent intent = toTeamIntent(eventId, request);
            Long teamId = request.getTeamId();
            RegistrationView.TeamView existing = registrationService
                    .findTeamRegistration(eventId, teamId, auth.getName())
                    .orElseThrow(() -> new IllegalStateException("Registration not found for this event and team"));
            RegistrationView.TeamView view = (RegistrationView.TeamView)
                    registrationService.update(RegistrationHandle.team(existing.id()), intent, auth.getName());
            return ResponseEntity.ok(view);
        } catch (AccessDeniedException e) {
            throw e;
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @GetMapping("/team/{teamId}/registrations")
    public ResponseEntity<?> getTeamRegistrations(@PathVariable Long teamId, Authentication auth) {
        List<RegistrationView.TeamView> views = registrationService.listForTeam(teamId, auth.getName());
        return ResponseEntity.ok(views);
    }

    @PutMapping("/registrations/{registrationId}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> updateRegistrationStatus(@PathVariable Long registrationId,
                                                      Authentication auth,
                                                      @Valid @RequestBody UpdateRegistrationStatusRequest request) {
        RegistrationView view = registrationService.transition(
                RegistrationHandle.team(registrationId), request.getStatus(), auth.getName());
        return ResponseEntity.ok(view);
    }

    // ========== PLAYER REGISTRATION ==========

    @PostMapping("/{eventId}/register/player")
    public ResponseEntity<?> registerPlayer(@PathVariable Long eventId,
                                            Authentication auth,
                                            @Valid @RequestBody RegisterIndividualRequest request) {
        try {
            RegistrationIntent intent = toIndividualIntent(eventId, request);
            RegistrationView.IndividualView view = (RegistrationView.IndividualView)
                    registrationService.register(intent, auth.getName());
            return ResponseEntity.status(HttpStatus.CREATED).body(view);
        } catch (AccessDeniedException e) {
            throw e;
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @PutMapping("/player-registrations/{regId}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> updatePlayerRegStatus(@PathVariable Long regId,
                                                   Authentication auth,
                                                   @Valid @RequestBody UpdateRegistrationStatusRequest request) {
        RegistrationView view = registrationService.transition(
                RegistrationHandle.individual(regId), request.getStatus(), auth.getName());
        return ResponseEntity.ok(view);
    }

    @GetMapping("/my-registrations")
    public ResponseEntity<?> getMyRegistrations(Authentication auth) {
        List<RegistrationView> views = registrationService.listForUser(auth.getName());
        return ResponseEntity.ok(views);
    }

    // ========== helpers ==========

    private static RegistrationIntent.TeamIntent toTeamIntent(Long eventId, RegisterTeamRequest r) {
        return new RegistrationIntent.TeamIntent(
                eventId,
                r.getTeamId(),
                r.getPackageId(),
                r.getDivisionId(),
                r.getAssignedPlayers() != null ? r.getAssignedPlayers() : List.of(),
                r.getPurchasedSlots() != null ? r.getPurchasedSlots() : 0,
                r.getNotes()
        );
    }

    private static RegistrationIntent.IndividualIntent toIndividualIntent(Long eventId, RegisterIndividualRequest r) {
        return new RegistrationIntent.IndividualIntent(
                eventId,
                r.getPackageId(),
                r.getDivisionId(),
                r.getJerseySize(),
                r.getShortsSize(),
                r.getTeamName(),
                r.getCategory(),
                r.getHasTeam(),
                r.getVideoUrl(),
                r.getNotes()
        );
    }
}
