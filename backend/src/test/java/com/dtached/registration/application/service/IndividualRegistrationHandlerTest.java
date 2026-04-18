package com.dtached.registration.application.service;
import com.dtached.event.domain.entity.EventPackage;
import com.dtached.player.domain.entity.Player;
import com.dtached.registration.domain.entity.PlayerEventRegistration;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.auth.domain.entity.User;
import com.dtached.registration.domain.entity.PlayerEventRegistration;
import com.dtached.registration.domain.value.RegistrationHandle;
import com.dtached.registration.domain.value.RegistrationIntent;
import com.dtached.registration.domain.value.RegistrationView;

import com.dtached.event.domain.entity.*;
import com.dtached.shared.domain.enums.UserRole;
import com.dtached.registration.port.RegistrationEventContext;
import com.dtached.registration.port.RegistrationEventContextPort;
import com.dtached.registration.infrastructure.repository.PlayerEventRegistrationRepository;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.team.infrastructure.repository.TeamDivisionRepository;
import com.dtached.team.infrastructure.repository.TeamStaffRepository;
import com.dtached.audit.application.service.AuditService;
import com.dtached.notification.application.service.EmailService;
import com.dtached.team.application.service.TeamAuthorizationHelper;
import com.dtached.auth.application.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.*;
import com.dtached.auth.domain.entity.User;
import com.dtached.player.domain.entity.Player;

@ExtendWith(MockitoExtension.class)
class IndividualRegistrationHandlerTest {

    @Mock private RegistrationEventContextPort eventContextPort;
    @Mock private PlayerEventRegistrationRepository playerRegRepository;
    @Mock private PlayerRepository playerRepository;
    @Mock private UserService userService;
    @Mock private TeamStaffRepository teamStaffRepository;
    @Mock private TeamDivisionRepository teamDivisionRepository;
    @Mock private EmailService emailService;
    @Mock private AuditService auditService;

    private IndividualRegistrationHandler handler;

    @BeforeEach
    void setUp() {
        TeamAuthorizationHelper authHelper = new TeamAuthorizationHelper(teamStaffRepository, teamDivisionRepository, userService);
        handler = new IndividualRegistrationHandler(
                eventContextPort, playerRegRepository,
                playerRepository, authHelper, emailService, auditService);
    }

    private TournamentEvent publishedEvent(Long id) {
        return TournamentEvent.builder()
                .id(id).name("Summer Cup").status("PUBLISHED")
                .registrationDeadline(LocalDate.now().plusDays(30))
                .build();
    }

    private User player(String email) {
        return User.builder().id(77L).email(email).firstName("Jane").lastName("Doe")
                .role(UserRole.PLAYER).build();
    }

    private User admin() {
        return User.builder().id(999L).email("admin@test.com").role(UserRole.ADMIN).build();
    }

    // ========== register ==========

    @Test
    void register_happyPath_createsRegistration() {
        TournamentEvent event = publishedEvent(42L);
        User user = player("jane@test.com");
        Player profile = Player.builder().id(101L).user(user).build();

        when(eventContextPort.loadForRegistration(42L, null, null))
                .thenReturn(new RegistrationEventContext(event, null, null));
        when(userService.findByEmail("jane@test.com")).thenReturn(user);
        when(playerRegRepository.findByEventIdAndUserId(42L, 77L)).thenReturn(Optional.empty());
        when(playerRepository.findFirstByUserId(77L)).thenReturn(Optional.of(profile));
        when(playerRegRepository.save(any(PlayerEventRegistration.class))).thenAnswer(inv -> {
            PlayerEventRegistration r = inv.getArgument(0);
            r.setId(500L);
            r.setRegisteredAt(LocalDateTime.of(2026, 1, 15, 10, 0));
            return r;
        });

        RegistrationIntent.IndividualIntent intent = new RegistrationIntent.IndividualIntent(
                42L, null, null, "L", "M", null, "SKILLS", false, null, "solo");
        RegistrationView.IndividualView view = handler.register(intent, "jane@test.com");

        assertEquals(500L, view.id());
        assertEquals(42L, view.eventId());
        assertEquals(77L, view.userId());
        assertEquals("L", view.jerseySize());
        assertEquals("PENDING", view.status());
        assertEquals("TEAM_MANAGED", view.paymentStatus());
    }

    @Test
    void register_rejectsUnpublishedEvent() {
        TournamentEvent draft = TournamentEvent.builder().id(42L).status("DRAFT").build();
        when(eventContextPort.loadForRegistration(42L, null, null))
                .thenReturn(new RegistrationEventContext(draft, null, null));

        RegistrationIntent.IndividualIntent intent = new RegistrationIntent.IndividualIntent(
                42L, null, null, null, null, null, null, false, null, null);
        assertThrows(IllegalStateException.class, () -> handler.register(intent, "jane@test.com"));
    }

    @Test
    void register_rejectsDuplicateEntry() {
        TournamentEvent event = publishedEvent(42L);
        User user = player("jane@test.com");
        PlayerEventRegistration existing = PlayerEventRegistration.builder().id(88L).build();

        when(eventContextPort.loadForRegistration(42L, null, null))
                .thenReturn(new RegistrationEventContext(event, null, null));
        when(userService.findByEmail("jane@test.com")).thenReturn(user);
        when(playerRegRepository.findByEventIdAndUserId(42L, 77L)).thenReturn(Optional.of(existing));

        RegistrationIntent.IndividualIntent intent = new RegistrationIntent.IndividualIntent(
                42L, null, null, null, null, null, null, false, null, null);
        assertThrows(IllegalStateException.class, () -> handler.register(intent, "jane@test.com"));
    }

    @Test
    void register_rejectsTeamScopedPackage() {
        TournamentEvent event = publishedEvent(42L);
        EventPackage pkg = EventPackage.builder().id(11L).scope("TEAM").event(event).build();

        when(eventContextPort.loadForRegistration(42L, null, 11L))
                .thenReturn(new RegistrationEventContext(event, null, pkg));

        RegistrationIntent.IndividualIntent intent = new RegistrationIntent.IndividualIntent(
                42L, 11L, null, null, null, null, null, false, null, null);
        // Scope guard fires before auth/dedup checks.
        assertThrows(IllegalArgumentException.class, () -> handler.register(intent, "jane@test.com"));
    }

    @Test
    void register_worksWithoutExistingPlayerProfile() {
        TournamentEvent event = publishedEvent(42L);
        User user = player("jane@test.com");

        when(eventContextPort.loadForRegistration(42L, null, null))
                .thenReturn(new RegistrationEventContext(event, null, null));
        when(userService.findByEmail("jane@test.com")).thenReturn(user);
        when(playerRegRepository.findByEventIdAndUserId(42L, 77L)).thenReturn(Optional.empty());
        when(playerRepository.findFirstByUserId(77L)).thenReturn(Optional.empty());
        when(playerRegRepository.save(any(PlayerEventRegistration.class))).thenAnswer(inv -> {
            PlayerEventRegistration r = inv.getArgument(0);
            r.setId(500L);
            r.setRegisteredAt(LocalDateTime.now());
            return r;
        });

        RegistrationIntent.IndividualIntent intent = new RegistrationIntent.IndividualIntent(
                42L, null, null, null, null, null, null, false, null, null);
        RegistrationView.IndividualView view = handler.register(intent, "jane@test.com");

        assertEquals(500L, view.id());
    }

    // ========== update ==========

    @Test
    void update_changesFieldsAndPackage() {
        TournamentEvent event = publishedEvent(42L);
        User user = player("jane@test.com");
        EventPackage pkg = EventPackage.builder().id(13L).scope("PLAYER").event(event).build();
        PlayerEventRegistration existing = PlayerEventRegistration.builder()
                .id(500L).event(event).user(user)
                .status("PENDING").paymentStatus("TEAM_MANAGED")
                .jerseySize("L").shortsSize("M").hasTeam(false)
                .registeredAt(LocalDateTime.of(2026, 1, 15, 10, 0))
                .build();

        when(playerRegRepository.findById(500L)).thenReturn(Optional.of(existing));
        when(userService.findByEmail("jane@test.com")).thenReturn(user);
        when(eventContextPort.loadForRegistration(42L, null, 13L))
                .thenReturn(new RegistrationEventContext(event, null, pkg));
        when(playerRegRepository.save(any(PlayerEventRegistration.class))).thenAnswer(inv -> inv.getArgument(0));

        RegistrationIntent.IndividualIntent intent = new RegistrationIntent.IndividualIntent(
                42L, 13L, null, "XL", "L", null, "COMPETITIVE", true, "http://vid", "updated");
        RegistrationView.IndividualView view = handler.update(500L, intent, "jane@test.com");

        assertEquals(13L, view.packageId());
        assertEquals("XL", view.jerseySize());
        assertEquals("COMPETITIVE", view.category());
        assertEquals(true, view.hasTeam());
    }

    @Test
    void update_requiresOwnerOrAdmin() {
        TournamentEvent event = publishedEvent(42L);
        User owner = player("jane@test.com");
        User otherUser = User.builder().id(88L).email("mallory@test.com").role(UserRole.PLAYER).build();
        PlayerEventRegistration existing = PlayerEventRegistration.builder()
                .id(500L).event(event).user(owner)
                .status("PENDING").registeredAt(LocalDateTime.now())
                .build();

        when(playerRegRepository.findById(500L)).thenReturn(Optional.of(existing));
        when(userService.findByEmail("mallory@test.com")).thenReturn(otherUser);

        RegistrationIntent.IndividualIntent intent = new RegistrationIntent.IndividualIntent(
                42L, null, null, null, null, null, null, false, null, null);
        assertThrows(AccessDeniedException.class, () -> handler.update(500L, intent, "mallory@test.com"));
    }

    @Test
    void update_adminCanEditAnyone() {
        TournamentEvent event = publishedEvent(42L);
        User owner = player("jane@test.com");
        PlayerEventRegistration existing = PlayerEventRegistration.builder()
                .id(500L).event(event).user(owner)
                .status("PENDING").paymentStatus("TEAM_MANAGED")
                .registeredAt(LocalDateTime.now())
                .build();

        when(playerRegRepository.findById(500L)).thenReturn(Optional.of(existing));
        when(userService.findByEmail("admin@test.com")).thenReturn(admin());
        when(playerRegRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        RegistrationIntent.IndividualIntent intent = new RegistrationIntent.IndividualIntent(
                42L, null, null, "XL", null, null, null, false, null, null);
        RegistrationView.IndividualView view = handler.update(500L, intent, "admin@test.com");

        assertEquals("XL", view.jerseySize());
    }

    // ========== transition ==========

    @Test
    void transition_admin_promotesPendingToAccepted_sendsEmail() {
        TournamentEvent event = publishedEvent(42L);
        User user = player("jane@test.com");
        PlayerEventRegistration reg = PlayerEventRegistration.builder()
                .id(500L).event(event).user(user).hasTeam(false)
                .status("PENDING").paymentStatus("TEAM_MANAGED")
                .registeredAt(LocalDateTime.now()).build();

        when(playerRegRepository.findById(500L)).thenReturn(Optional.of(reg));
        when(userService.findByEmail("admin@test.com")).thenReturn(admin());
        when(playerRegRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        RegistrationView.IndividualView view = handler.transition(500L, "ACCEPTED", "admin@test.com");

        assertEquals("ACCEPTED", view.status());
        verify(emailService).sendPlayerRegistrationNotice(eq("jane@test.com"), anyString(),
                eq("Summer Cup"), anyBoolean());
    }

    @Test
    void transition_rejectsIllegalMove() {
        TournamentEvent event = publishedEvent(42L);
        User user = player("jane@test.com");
        PlayerEventRegistration rejected = PlayerEventRegistration.builder()
                .id(500L).event(event).user(user).status("REJECTED")
                .registeredAt(LocalDateTime.now()).build();

        when(playerRegRepository.findById(500L)).thenReturn(Optional.of(rejected));
        when(userService.findByEmail("admin@test.com")).thenReturn(admin());

        assertThrows(IllegalStateException.class, () -> handler.transition(500L, "ACCEPTED", "admin@test.com"));
    }

    @Test
    void transition_requiresAdmin() {
        TournamentEvent event = publishedEvent(42L);
        User user = player("jane@test.com");
        PlayerEventRegistration reg = PlayerEventRegistration.builder()
                .id(500L).event(event).user(user).status("PENDING")
                .registeredAt(LocalDateTime.now()).build();

        when(playerRegRepository.findById(500L)).thenReturn(Optional.of(reg));
        when(userService.findByEmail("jane@test.com")).thenReturn(user);

        assertThrows(AccessDeniedException.class, () -> handler.transition(500L, "ACCEPTED", "jane@test.com"));
    }

    @Test
    void transition_emailFailureDoesNotAbortTransaction() {
        TournamentEvent event = publishedEvent(42L);
        User user = player("jane@test.com");
        PlayerEventRegistration reg = PlayerEventRegistration.builder()
                .id(500L).event(event).user(user).hasTeam(false)
                .status("PENDING").paymentStatus("TEAM_MANAGED")
                .registeredAt(LocalDateTime.now()).build();

        when(playerRegRepository.findById(500L)).thenReturn(Optional.of(reg));
        when(userService.findByEmail("admin@test.com")).thenReturn(admin());
        when(playerRegRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        doThrow(new RuntimeException("smtp down"))
                .when(emailService).sendPlayerRegistrationNotice(anyString(), anyString(), anyString(), anyBoolean());

        ArgumentCaptor<PlayerEventRegistration> captor = ArgumentCaptor.forClass(PlayerEventRegistration.class);

        // Should NOT throw despite email failure
        assertDoesNotThrow(() -> handler.transition(500L, "ACCEPTED", "admin@test.com"));
        verify(playerRegRepository).save(captor.capture());
        assertEquals("ACCEPTED", captor.getValue().getStatus());
    }

    @Test
    void transition_emailFailure_writesEmailFailedAuditEntry() {
        // Issue #227: when email delivery fails after a status transition the handler
        // must write an EMAIL_FAILED audit entry so admins can see the inconsistency.
        TournamentEvent event = publishedEvent(42L);
        User user = player("jane@test.com");
        PlayerEventRegistration reg = PlayerEventRegistration.builder()
                .id(500L).event(event).user(user).hasTeam(false)
                .status("PENDING").paymentStatus("TEAM_MANAGED")
                .registeredAt(LocalDateTime.now()).build();

        when(playerRegRepository.findById(500L)).thenReturn(Optional.of(reg));
        when(userService.findByEmail("admin@test.com")).thenReturn(admin());
        when(playerRegRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        doThrow(new RuntimeException("smtp down"))
                .when(emailService).sendPlayerRegistrationNotice(anyString(), anyString(), anyString(), anyBoolean());

        handler.transition(500L, "ACCEPTED", "admin@test.com");

        // Verify audit log was written with EMAIL_FAILED action
        verify(auditService).logAction(
                eq("PLAYER_EVENT_REGISTRATIONS"),
                eq(500L),
                eq("EMAIL_FAILED"),
                isNull(),   // system-triggered failure — player is not the actor (performedBy = null)
                any(),
                anyString());
    }

    // ========== cancel ==========

    @Test
    void cancel_allowedByOwner() {
        TournamentEvent event = publishedEvent(42L);
        User owner = player("jane@test.com");
        PlayerEventRegistration reg = PlayerEventRegistration.builder()
                .id(500L).event(event).user(owner)
                .status("PENDING").registeredAt(LocalDateTime.now()).build();

        when(playerRegRepository.findById(500L)).thenReturn(Optional.of(reg));
        when(userService.findByEmail("jane@test.com")).thenReturn(owner);
        when(playerRegRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        handler.cancel(500L, "jane@test.com");

        ArgumentCaptor<PlayerEventRegistration> captor = ArgumentCaptor.forClass(PlayerEventRegistration.class);
        verify(playerRegRepository).save(captor.capture());
        assertEquals("CANCELLED", captor.getValue().getStatus());
    }

    @Test
    void cancel_rejectedForStranger() {
        TournamentEvent event = publishedEvent(42L);
        User owner = player("jane@test.com");
        User stranger = User.builder().id(88L).email("mal@test.com").role(UserRole.PLAYER).build();
        PlayerEventRegistration reg = PlayerEventRegistration.builder()
                .id(500L).event(event).user(owner)
                .status("PENDING").registeredAt(LocalDateTime.now()).build();

        when(playerRegRepository.findById(500L)).thenReturn(Optional.of(reg));
        when(userService.findByEmail("mal@test.com")).thenReturn(stranger);

        assertThrows(AccessDeniedException.class, () -> handler.cancel(500L, "mal@test.com"));
    }

    // ========== read ==========

    @Test
    void find_returnsEmptyForMissingId() {
        when(playerRegRepository.findById(999L)).thenReturn(Optional.empty());
        assertTrue(handler.find(999L).isEmpty());
    }

    @Test
    void listForEvent_mapsAllToIndividualViews() {
        TournamentEvent event = publishedEvent(42L);
        User u1 = player("a@test.com"); User u2 = player("b@test.com");
        u2.setId(78L); u2.setFirstName("Bob");
        PlayerEventRegistration r1 = PlayerEventRegistration.builder()
                .id(1L).event(event).user(u1).status("PENDING").paymentStatus("TEAM_MANAGED")
                .registeredAt(LocalDateTime.now()).build();
        PlayerEventRegistration r2 = PlayerEventRegistration.builder()
                .id(2L).event(event).user(u2).status("ACCEPTED").paymentStatus("PAID")
                .registeredAt(LocalDateTime.now()).build();

        when(playerRegRepository.findByEventId(42L)).thenReturn(List.of(r1, r2));

        List<RegistrationView.IndividualView> views = handler.listForEvent(42L);
        assertEquals(2, views.size());
    }

    @Test
    void listForUser_returnsIndividualRegistrationsForUser() {
        TournamentEvent event = publishedEvent(42L);
        User user = player("jane@test.com");
        PlayerEventRegistration reg = PlayerEventRegistration.builder()
                .id(1L).event(event).user(user).status("PENDING").paymentStatus("TEAM_MANAGED")
                .registeredAt(LocalDateTime.now()).build();

        when(playerRegRepository.findByUserId(77L)).thenReturn(List.of(reg));

        List<RegistrationView.IndividualView> views = handler.listForUser(77L);
        assertEquals(1, views.size());
    }

    @Test
    void countForEvent_returnsRepoCount() {
        when(playerRegRepository.countByEventId(42L)).thenReturn(42L);
        assertEquals(42L, handler.countForEvent(42L));
    }
}
