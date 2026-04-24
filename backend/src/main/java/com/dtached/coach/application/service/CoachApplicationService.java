package com.dtached.coach.application.service;


import com.dtached.audit.application.service.AuditService;
import com.dtached.coach.api.request.SubmitCoachApplicationRequest;
import com.dtached.coach.domain.entity.CoachApplication;
import com.dtached.auth.domain.entity.User;
import com.dtached.shared.domain.enums.UserRole;
import com.dtached.team.application.provisioning.CoachDetails;
import com.dtached.team.application.provisioning.ProvisionedTeam;
import com.dtached.team.application.provisioning.ProvisioningContext;
import com.dtached.team.application.provisioning.TeamDetails;
import com.dtached.team.application.provisioning.TeamProvisioningCommand;
import com.dtached.team.application.provisioning.TeamProvisioningFacade;
import com.dtached.coach.infrastructure.repository.CoachApplicationRepository;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.coach.api.response.CoachApplicationSummaryDTO;
import com.dtached.coach.infrastructure.mapper.CoachApplicationMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import com.dtached.auth.application.service.UserService;
import com.dtached.notification.port.NotificationPort;
import com.dtached.player.application.service.PlayerCrudService;
import com.dtached.team.domain.event.TeamProvisioned;

@Service
@RequiredArgsConstructor
@Slf4j
public class CoachApplicationService {

    private final CoachApplicationRepository applicationRepo;
    private final UserRepository userRepo;
    private final UserService userService;
    private final AuditService auditService;
    private final TeamProvisioningFacade teamProvisioningFacade;
    private final NotificationPort notificationPort;
    private final CoachApplicationMapper coachApplicationMapper;
    private final PlayerCrudService playerCrudService;

    /**
     * Submit a new coach/team-manager application.
     */
    @Transactional
    public CoachApplication submit(String email, SubmitCoachApplicationRequest form) {
        User user = userService.findByEmail(email);

        // Check if already applied
        applicationRepo.findByUserIdOrderByCreatedAtDesc(user.getId())
                .ifPresent(existing -> {
                    if (!"REJECTED".equals(existing.getStatus())) {
                        throw new IllegalStateException("You already have a pending or approved application.");
                    }
                });

        CoachApplication app = CoachApplication.builder()
                .user(user)
                .fullName(form.getFullName() != null ? form.getFullName()
                        : user.getFirstName() + " " + user.getLastName())
                .email(form.getEmail() != null ? form.getEmail() : user.getEmail())
                .phone(form.getPhone())
                .teamName(form.getTeamName())
                .leagueOrOrg(form.getLeagueOrOrg())
                .city(form.getCity())
                .socialOrWebsite(form.getSocialOrWebsite())
                .notes(form.getNotes())
                .status("APPLIED")
                .build();

        return applicationRepo.save(app);
    }

    /**
     * Public submission — no user account required (Contact page forms).
     */
    @Transactional
    public CoachApplication submitPublic(SubmitCoachApplicationRequest form) {
        CoachApplication app = CoachApplication.builder()
                .user(null)
                .fullName(form.getFullName() != null ? form.getFullName() : "")
                .email(form.getEmail() != null ? form.getEmail() : "")
                .phone(form.getPhone())
                .teamName(form.getTeamName())
                .leagueOrOrg(form.getLeagueOrOrg())
                .city(form.getCity())
                .socialOrWebsite(form.getSocialOrWebsite())
                .notes(form.getNotes())
                .status("APPLIED")
                .build();

        return applicationRepo.save(app);
    }

    /**
     * Get a user's latest application.
     */
    public Object getMyApplication(String email) {
        User user = userService.findByEmail(email);

        return applicationRepo.findByUserIdOrderByCreatedAtDesc(user.getId())
                .map(coachApplicationMapper::toSummaryDTO)
                .orElse(CoachApplicationSummaryDTO.builder().status("NONE").build());
    }

    /**
     * Admin: get all applications.
     */
    public List<CoachApplication> getAllApplications() {
        return applicationRepo.findAllByOrderByCreatedAtDesc();
    }

    /**
     * Admin: approve an application — upgrades the user to COACH role.
     * Handles both authenticated (user FK set) and public (user FK null) submissions.
     */
    @Transactional
    public CoachApplication approve(Long applicationId) {
        CoachApplication app = applicationRepo.findById(applicationId)
                .orElseThrow(() -> new RuntimeException("Application not found"));

        app.approve();

        // Resolve the user — either from the FK or by email lookup
        User user = app.getUser();
        if (user == null && app.getEmail() != null && !app.getEmail().isBlank()) {
            user = userRepo.findByEmail(app.getEmail().toLowerCase().trim()).orElse(null);
            // Link the user to the application for future reference
            if (user != null) {
                app.setUser(user);
            }
        }

        applicationRepo.save(app);

        // Upgrade user role to COACH
        if (user != null) {
            if (user.getRole() == UserRole.PLAYER || user.getRole() == null) {
                user.setRole(UserRole.COACH);
                userRepo.save(user);
                log.info("✅ Promoted {} from PLAYER to COACH via coach application #{}", user.getEmail(), app.getId());
            }

            // Notify the coach
            notificationPort.send(user.getId(), "COACH_APPROVED",
                    "Your coach application has been approved!",
                    "You now have coach access on Dtached. You can create or join a team.",
                    null);
        } else {
            log.warn("⚠️ Coach application #{} approved but no matching user account found for email: {}", app.getId(), app.getEmail());
        }

        auditService.logAction("COACH_APPLICATIONS", app.getId(), "APPROVE", null, null,
                "Approved coach application for: " + app.getFullName() + " (" + app.getEmail() + ")"
                + (user == null ? " [NO ACCOUNT FOUND]" : ""));

        return app;
    }

    /**
     * Admin: approve and auto-provision a team from the application data.
     * Used when the application contains team info (team name, city, etc.).
     *
     * <p>Delegates persistence + event fanout to
     * {@link TeamProvisioningFacade} — the email, audit, and in-app
     * notification side effects for the new team come from listeners on
     * the published {@code TeamProvisioned} event (see RFC B1 / #328).
     */
    @Transactional
    public Map<String, Object> approveAndProvision(Long applicationId) {
        CoachApplication app = approve(applicationId);

        if (app.getTeamName() == null || app.getTeamName().isBlank()) {
            return Map.of("message", "Approved (no team to provision)", "applicationId", app.getId());
        }

        TeamProvisioningCommand cmd = new TeamProvisioningCommand(
                TeamDetails.fromApplication(app),
                CoachDetails.fromApplication(app),
                ProvisioningContext.fromApplication(app, app.getUser()));

        try {
            ProvisionedTeam result = teamProvisioningFacade.provision(cmd);
            log.info("Auto-provisioned team '{}' from coach app #{} (correlationId={})",
                    result.teamName(), app.getId(), cmd.context().correlationId());

            return Map.of(
                    "message", "Approved & team provisioned",
                    "applicationId", app.getId(),
                    "teamId", result.teamId(),
                    "teamName", result.teamName(),
                    "teamTag", result.teamTag(),
                    "divisionInviteCode", result.divisionInviteCode()
            );
        } catch (Exception e) {
            log.warn("Coach app #{} approved but team provisioning failed: {}", app.getId(), e.getMessage());
            return Map.of(
                    "message", "Approved but team provisioning failed: " + e.getMessage(),
                    "applicationId", app.getId()
            );
        }
    }

    /**
     * Admin: reject an application.
     */
    @Transactional
    public CoachApplication reject(Long applicationId, String adminNotes) {
        CoachApplication app = applicationRepo.findById(applicationId)
                .orElseThrow(() -> new RuntimeException("Application not found"));

        // If revoking an approved application, downgrade user role
        if ("APPROVED".equals(app.getStatus()) && app.getUser() != null) {
            User user = app.getUser();
            user.setRole(UserRole.PLAYER);
            userRepo.save(user);
            playerCrudService.ensurePlayerForUser(user);
        }

        app.reject(adminNotes);
        CoachApplication saved = applicationRepo.save(app);
        auditService.logAction("COACH_APPLICATIONS", saved.getId(), "REJECT", null, null,
                "Rejected coach application for: " + saved.getFullName() + " (" + saved.getEmail() + ")" + (adminNotes != null ? " — " + adminNotes : ""));
        return saved;
    }

    /**
     * Admin: archive an application (hide from default view).
     */
    @Transactional
    public CoachApplication archive(Long applicationId) {
        CoachApplication app = applicationRepo.findById(applicationId)
                .orElseThrow(() -> new RuntimeException("Application not found"));
        app.setStatus("ARCHIVED");
        app.setReviewedAt(LocalDateTime.now());
        CoachApplication saved = applicationRepo.save(app);
        auditService.logAction("COACH_APPLICATIONS", saved.getId(), "ARCHIVE", null, null,
                "Archived coach application for: " + saved.getFullName());
        return saved;
    }

    /**
     * Admin: reconsider a rejected/archived application — resets status back to APPLIED.
     */
    @Transactional
    public CoachApplication reconsider(Long applicationId) {
        CoachApplication app = applicationRepo.findById(applicationId)
                .orElseThrow(() -> new RuntimeException("Application not found"));

        if (!"REJECTED".equals(app.getStatus()) && !"ARCHIVED".equals(app.getStatus())) {
            throw new IllegalStateException("Only rejected or archived applications can be reconsidered.");
        }

        app.setStatus("APPLIED");
        app.setAdminNotes(null);
        app.setReviewedAt(null);
        CoachApplication saved = applicationRepo.save(app);

        auditService.logAction("COACH_APPLICATIONS", saved.getId(), "RECONSIDER", null, null,
                "Reconsidered coach application for: " + saved.getFullName() + " (" + saved.getEmail() + ")");

        log.info("♻️ Reconsidered coach application #{} for {}", saved.getId(), saved.getFullName());
        return saved;
    }
}
