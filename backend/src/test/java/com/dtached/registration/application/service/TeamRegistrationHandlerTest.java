package com.dtached.registration.application.service;
import com.dtached.event.domain.entity.EventPackage;
import com.dtached.registration.domain.entity.EventRegistration;
import com.dtached.registration.domain.entity.EventRegistrationPlayer;
import com.dtached.player.domain.entity.Player;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.auth.domain.entity.User;
import com.dtached.registration.domain.entity.EventRegistration;
import com.dtached.registration.domain.entity.EventRegistrationPlayer;
import com.dtached.registration.domain.value.RegistrationHandle;
import com.dtached.registration.domain.value.RegistrationIntent;
import com.dtached.registration.domain.value.RegistrationView;

import com.dtached.event.domain.entity.*;
import com.dtached.shared.domain.enums.TeamStaffRole;
import com.dtached.shared.domain.enums.UserRole;
import com.dtached.audit.application.service.AuditService;
import com.dtached.notification.port.EmailPort;
import com.dtached.registration.port.RegistrationEventContext;
import com.dtached.registration.port.RegistrationEventContextPort;
import com.dtached.registration.infrastructure.repository.EventRegistrationPlayerRepository;
import com.dtached.registration.infrastructure.repository.EventRegistrationRepository;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.team.infrastructure.repository.TeamDivisionRepository;
import com.dtached.team.infrastructure.repository.TeamRepository;
import com.dtached.team.infrastructure.repository.TeamStaffRepository;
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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.*;
import com.dtached.auth.domain.entity.User;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.player.domain.entity.Player;

@ExtendWith(MockitoExtension.class)
class TeamRegistrationHandlerTest {

    @Mock private RegistrationEventContextPort eventContextPort;
    @Mock private EventRegistrationRepository registrationRepository;
    @Mock private EventRegistrationPlayerRepository eventRegPlayerRepository;
    @Mock private PlayerRepository playerRepository;
    @Mock private UserService userService;
    @Mock private TeamRepository teamRepository;
    @Mock private TeamStaffRepository teamStaffRepository;
    @Mock private TeamDivisionRepository teamDivisionRepository;
    @Mock private EmailPort emailPort;
    @Mock private AuditService auditService;

    private TeamRegistrationHandler handler;

    @BeforeEach
    void setUp() {
        TeamAuthorizationHelper authHelper = new TeamAuthorizationHelper(teamStaffRepository, teamDivisionRepository, userService);
        handler = new TeamRegistrationHandler(
                eventContextPort,
                registrationRepository,
                eventRegPlayerRepository,
                playerRepository,
                teamRepository,
                teamStaffRepository,
                authHelper,
                emailPort,
                auditService);
    }

    private TournamentEvent publishedEvent(Long id) {
        return TournamentEvent.builder()
                .id(id).name("Summer Cup").status("PUBLISHED")
                .registrationDeadline(LocalDate.now().plusDays(30))
                .maxTeams(16).build();
    }

    private User coach(String email) {
        return User.builder().id(1L).email(email).role(UserRole.COACH).build();
    }

    private User admin() {
        return User.builder().id(999L).email("admin@test.com").role(UserRole.ADMIN).build();
    }

    private Team team(Long id, String name) {
        return Team.builder().id(id).name(name).build();
    }

    // ========== register ==========

    @Test
    void register_happyPath_createsRegistration() {
        TournamentEvent event = publishedEvent(42L);
        User coach = coach("coach@test.com");
        Team team = team(7L, "Hawks");
        TeamStaff staff = TeamStaff.builder().id(1L).user(coach).team(team).build();

        when(eventContextPort.loadForRegistration(42L, null, null))
                .thenReturn(new RegistrationEventContext(event, null, null));
        when(userService.findByEmail("coach@test.com")).thenReturn(coach);
        when(teamStaffRepository.findByUserIdAndTeamId(1L, 7L)).thenReturn(Optional.of(staff));
        when(registrationRepository.findByEventIdAndTeamId(42L, 7L)).thenReturn(Optional.empty());
        when(registrationRepository.countByEventId(42L)).thenReturn(3L);
        when(registrationRepository.save(any(EventRegistration.class)))
                .thenAnswer(inv -> {
                    EventRegistration r = inv.getArgument(0);
                    r.setId(100L);
                    r.setRegisteredAt(LocalDateTime.of(2026, 1, 15, 10, 0));
                    return r;
                });

        RegistrationIntent.TeamIntent intent = new RegistrationIntent.TeamIntent(
                42L, 7L, null, null, List.of(), 0, "rookie squad");
        RegistrationView.TeamView view = handler.register(intent, "coach@test.com");

        assertEquals(100L, view.id());
        assertEquals(42L, view.eventId());
        assertEquals(7L, view.teamId());
        assertEquals("PENDING", view.status());
        assertEquals("UNPAID", view.paymentStatus());
    }

    @Test
    void register_withPackage_validatesScope() {
        TournamentEvent event = publishedEvent(42L);
        User coach = coach("coach@test.com");
        Team team = team(7L, "Hawks");
        TeamStaff staff = TeamStaff.builder().user(coach).team(team).build();
        EventPackage pkg = EventPackage.builder().id(11L).scope("TEAM").event(event).build();

        when(eventContextPort.loadForRegistration(42L, null, 11L))
                .thenReturn(new RegistrationEventContext(event, null, pkg));
        when(userService.findByEmail("coach@test.com")).thenReturn(coach);
        when(teamStaffRepository.findByUserIdAndTeamId(1L, 7L)).thenReturn(Optional.of(staff));
        when(registrationRepository.findByEventIdAndTeamId(42L, 7L)).thenReturn(Optional.empty());
        when(registrationRepository.countByEventId(42L)).thenReturn(0L);
        when(registrationRepository.save(any(EventRegistration.class)))
                .thenAnswer(inv -> {
                    EventRegistration r = inv.getArgument(0);
                    r.setId(100L); r.setRegisteredAt(LocalDateTime.now());
                    return r;
                });

        RegistrationIntent.TeamIntent intent = new RegistrationIntent.TeamIntent(
                42L, 7L, 11L, null, List.of(), 0, null);
        RegistrationView.TeamView view = handler.register(intent, "coach@test.com");

        assertEquals(11L, view.packageId());
    }

    @Test
    void register_rejectsPlayerScopedPackage() {
        TournamentEvent event = publishedEvent(42L);
        EventPackage pkg = EventPackage.builder().id(11L).scope("PLAYER").event(event).build();

        when(eventContextPort.loadForRegistration(42L, null, 11L))
                .thenReturn(new RegistrationEventContext(event, null, pkg));

        RegistrationIntent.TeamIntent intent = new RegistrationIntent.TeamIntent(
                42L, 7L, 11L, null, List.of(), 0, null);

        // Scope guard fires before auth/dedup checks.
        assertThrows(IllegalArgumentException.class, () -> handler.register(intent, "coach@test.com"));
    }

    @Test
    void register_rejectsUnpublishedEvent() {
        TournamentEvent draft = TournamentEvent.builder().id(42L).status("DRAFT").build();
        when(eventContextPort.loadForRegistration(42L, null, null))
                .thenReturn(new RegistrationEventContext(draft, null, null));

        RegistrationIntent.TeamIntent intent = new RegistrationIntent.TeamIntent(
                42L, 7L, null, null, List.of(), 0, null);
        assertThrows(IllegalStateException.class, () -> handler.register(intent, "coach@test.com"));
    }

    @Test
    void register_rejectsDuplicateTeam() {
        TournamentEvent event = publishedEvent(42L);
        User coach = coach("coach@test.com");
        Team team = team(7L, "Hawks");
        TeamStaff staff = TeamStaff.builder().user(coach).team(team).build();
        EventRegistration existing = EventRegistration.builder().id(50L).build();

        when(eventContextPort.loadForRegistration(42L, null, null))
                .thenReturn(new RegistrationEventContext(event, null, null));
        when(registrationRepository.countByEventId(42L)).thenReturn(3L);
        when(userService.findByEmail("coach@test.com")).thenReturn(coach);
        when(teamStaffRepository.findByUserIdAndTeamId(1L, 7L)).thenReturn(Optional.of(staff));
        when(registrationRepository.findByEventIdAndTeamId(42L, 7L)).thenReturn(Optional.of(existing));

        RegistrationIntent.TeamIntent intent = new RegistrationIntent.TeamIntent(
                42L, 7L, null, null, List.of(), 0, null);
        assertThrows(IllegalStateException.class, () -> handler.register(intent, "coach@test.com"));
    }

    @Test
    void register_requiresManagedTeam() {
        TournamentEvent event = publishedEvent(42L);
        User coach = coach("coach@test.com");

        when(eventContextPort.loadForRegistration(42L, null, null))
                .thenReturn(new RegistrationEventContext(event, null, null));
        when(registrationRepository.countByEventId(42L)).thenReturn(0L);
        when(userService.findByEmail("coach@test.com")).thenReturn(coach);
        when(teamStaffRepository.findByUserIdAndTeamId(1L, 7L)).thenReturn(Optional.empty());

        RegistrationIntent.TeamIntent intent = new RegistrationIntent.TeamIntent(
                42L, 7L, null, null, List.of(), 0, null);
        assertThrows(AccessDeniedException.class, () -> handler.register(intent, "coach@test.com"));
    }

    @Test
    void register_batchLoadsPlayers_noPerIdQueries() {
        TournamentEvent event = publishedEvent(42L);
        User coach = coach("coach@test.com");
        Team team = team(7L, "Hawks");
        TeamStaff staff = TeamStaff.builder().user(coach).team(team).build();
        Player p1 = Player.builder().id(101L).build();
        Player p2 = Player.builder().id(102L).build();

        when(eventContextPort.loadForRegistration(42L, null, null))
                .thenReturn(new RegistrationEventContext(event, null, null));
        when(userService.findByEmail("coach@test.com")).thenReturn(coach);
        when(teamStaffRepository.findByUserIdAndTeamId(1L, 7L)).thenReturn(Optional.of(staff));
        when(registrationRepository.findByEventIdAndTeamId(42L, 7L)).thenReturn(Optional.empty());
        when(registrationRepository.countByEventId(42L)).thenReturn(0L);
        when(playerRepository.findAllById(List.of(101L, 102L))).thenReturn(List.of(p1, p2));
        when(registrationRepository.save(any(EventRegistration.class))).thenAnswer(inv -> {
            EventRegistration r = inv.getArgument(0);
            r.setId(100L); r.setRegisteredAt(LocalDateTime.now());
            return r;
        });

        RegistrationIntent.TeamIntent intent = new RegistrationIntent.TeamIntent(
                42L, 7L, null, null, List.of(101L, 102L), 0, null);
        handler.register(intent, "coach@test.com");

        verify(playerRepository).findAllById(List.of(101L, 102L));
        verify(playerRepository, never()).findById(any());
    }

    // ========== update ==========

    @Test
    void editingRosterKeepsPurchasedCoverageOnRetainedPlayers() {
        Team team = team(7L, "Hawks");
        User coach = coach("coach@test.com");
        EventRegistration reg = EventRegistration.builder()
                .id(100L).event(publishedEvent(42L)).team(team).build();
        EventRegistrationPlayer retained = EventRegistrationPlayer.builder()
                .id(1L).player(Player.builder().id(11L).build()).cardCoveragePurchased(true).build();
        EventRegistrationPlayer removed = EventRegistrationPlayer.builder()
                .id(2L).player(Player.builder().id(12L).build()).build();
        reg.addRegistrationPlayer(retained);
        reg.addRegistrationPlayer(removed);
        when(registrationRepository.findById(100L)).thenReturn(Optional.of(reg));
        when(userService.findByEmail("coach@test.com")).thenReturn(coach);
        when(teamStaffRepository.findByUserIdAndTeamId(1L, 7L))
                .thenReturn(Optional.of(TeamStaff.builder().user(coach).team(team).build()));
        when(playerRepository.findAllById(List.of(13L))).thenReturn(List.of(Player.builder().id(13L).build()));
        when(registrationRepository.save(reg)).thenReturn(reg);

        var result = handler.update(100L, new RegistrationIntent.TeamIntent(
                42L, 7L, null, null, List.of(11L, 13L), 0, null), "coach@test.com");

        assertEquals(List.of(11L, 13L), result.assignedPlayerIds());
        assertSame(retained, reg.getRegistrationPlayers().getFirst());
        assertTrue(retained.getCardCoveragePurchased());
        assertNull(removed.getEventRegistration());
    }

    @Test
    void update_replacesRosterAndPackage() {
        TournamentEvent event = publishedEvent(42L);
        User coach = coach("coach@test.com");
        Team team = team(7L, "Hawks");
        TeamStaff staff = TeamStaff.builder().user(coach).team(team).build();
        EventPackage newPkg = EventPackage.builder().id(22L).scope("TEAM").event(event).build();

        Player oldP = Player.builder().id(201L).build();
        EventRegistration existing = EventRegistration.builder()
                .id(100L).event(event).team(team)
                .status("PENDING").paymentStatus("UNPAID")
                .registeredAt(LocalDateTime.of(2026, 1, 15, 10, 0))
                .build();
        existing.setRegistrationPlayers(new java.util.ArrayList<>(List.of(
                EventRegistrationPlayer.builder().eventRegistration(existing).player(oldP).build()
        )));

        when(registrationRepository.findById(100L)).thenReturn(Optional.of(existing));
        when(userService.findByEmail("coach@test.com")).thenReturn(coach);
        when(teamStaffRepository.findByUserIdAndTeamId(1L, 7L)).thenReturn(Optional.of(staff));
        when(eventContextPort.loadForRegistration(42L, null, 22L))
                .thenReturn(new RegistrationEventContext(event, null, newPkg));
        Player newP1 = Player.builder().id(301L).build();
        Player newP2 = Player.builder().id(302L).build();
        when(playerRepository.findAllById(List.of(301L, 302L))).thenReturn(List.of(newP1, newP2));
        when(registrationRepository.save(any(EventRegistration.class))).thenAnswer(inv -> inv.getArgument(0));

        RegistrationIntent.TeamIntent newIntent = new RegistrationIntent.TeamIntent(
                42L, 7L, 22L, null, List.of(301L, 302L), 0, "updated notes");
        RegistrationView.TeamView view = handler.update(100L, newIntent, "coach@test.com");

        assertEquals(22L, view.packageId());
        assertEquals(List.of(301L, 302L), view.assignedPlayerIds());
    }

    @Test
    void update_notFound_throws() {
        when(registrationRepository.findById(100L)).thenReturn(Optional.empty());

        RegistrationIntent.TeamIntent intent = new RegistrationIntent.TeamIntent(
                42L, 7L, null, null, List.of(), 0, null);
        assertThrows(IllegalStateException.class, () -> handler.update(100L, intent, "coach@test.com"));
    }

    // ========== transition ==========

    @Test
    void transition_admin_promotesPendingToAccepted() {
        TournamentEvent event = publishedEvent(42L);
        Team team = team(7L, "Hawks");
        EventRegistration reg = EventRegistration.builder()
                .id(100L).event(event).team(team)
                .status("PENDING").paymentStatus("UNPAID")
                .registeredAt(LocalDateTime.of(2026, 1, 15, 10, 0))
                .build();
        reg.setRegistrationPlayers(List.of());

        when(registrationRepository.findById(100L)).thenReturn(Optional.of(reg));
        when(userService.findByEmail("admin@test.com")).thenReturn(admin());
        when(registrationRepository.save(any(EventRegistration.class))).thenAnswer(inv -> inv.getArgument(0));

        RegistrationView.TeamView view = handler.transition(100L, "ACCEPTED", "admin@test.com");

        assertEquals("ACCEPTED", view.status());
    }

    @Test
    void transition_rejectsIllegalTransition() {
        TournamentEvent event = publishedEvent(42L);
        EventRegistration rejected = EventRegistration.builder()
                .id(100L).event(event).team(team(7L, "H"))
                .status("REJECTED").paymentStatus("UNPAID")
                .registeredAt(LocalDateTime.now()).build();
        rejected.setRegistrationPlayers(List.of());

        when(registrationRepository.findById(100L)).thenReturn(Optional.of(rejected));
        when(userService.findByEmail("admin@test.com")).thenReturn(admin());

        assertThrows(IllegalStateException.class, () -> handler.transition(100L, "ACCEPTED", "admin@test.com"));
    }

    @Test
    void transition_requiresAdminRole() {
        EventRegistration reg = EventRegistration.builder()
                .id(100L).event(publishedEvent(42L)).team(team(7L, "H"))
                .status("PENDING").registeredAt(LocalDateTime.now()).build();

        when(registrationRepository.findById(100L)).thenReturn(Optional.of(reg));
        when(userService.findByEmail("coach@test.com")).thenReturn(coach("coach@test.com"));

        assertThrows(AccessDeniedException.class, () -> handler.transition(100L, "ACCEPTED", "coach@test.com"));
    }

    @Test
    void transition_admin_promotesPendingToAccepted_sendsCoachEmail() {
        TournamentEvent event = publishedEvent(42L);
        Team team = team(7L, "Hawks");
        User headCoach = User.builder().id(55L).email("head@test.com").firstName("Morgan").build();
        TeamStaff staff = TeamStaff.builder().id(11L).user(headCoach).team(team)
                .role(TeamStaffRole.HEAD_COACH).build();
        EventRegistration reg = EventRegistration.builder()
                .id(100L).event(event).team(team)
                .status("PENDING").paymentStatus("UNPAID")
                .registeredAt(LocalDateTime.of(2026, 1, 15, 10, 0))
                .build();
        reg.setRegistrationPlayers(List.of());

        when(registrationRepository.findById(100L)).thenReturn(Optional.of(reg));
        when(userService.findByEmail("admin@test.com")).thenReturn(admin());
        when(registrationRepository.save(any(EventRegistration.class))).thenAnswer(inv -> inv.getArgument(0));
        when(teamStaffRepository.findByTeamIdAndRoleWithUser(7L, TeamStaffRole.HEAD_COACH))
                .thenReturn(List.of(staff));

        handler.transition(100L, "ACCEPTED", "admin@test.com");

        verify(emailPort).sendTeamRegistrationNotice(
                eq("head@test.com"), eq("Morgan"), eq("Hawks"), eq("Summer Cup"), eq("Accepted"));
    }

    @Test
    void transition_noHeadCoach_doesNotBlockOrAudit() {
        TournamentEvent event = publishedEvent(42L);
        Team team = team(7L, "Hawks");
        EventRegistration reg = EventRegistration.builder()
                .id(100L).event(event).team(team)
                .status("PENDING").paymentStatus("UNPAID")
                .registeredAt(LocalDateTime.now()).build();
        reg.setRegistrationPlayers(List.of());

        when(registrationRepository.findById(100L)).thenReturn(Optional.of(reg));
        when(userService.findByEmail("admin@test.com")).thenReturn(admin());
        when(registrationRepository.save(any(EventRegistration.class))).thenAnswer(inv -> inv.getArgument(0));
        when(teamStaffRepository.findByTeamIdAndRoleWithUser(7L, TeamStaffRole.HEAD_COACH))
                .thenReturn(List.of());

        assertDoesNotThrow(() -> handler.transition(100L, "ACCEPTED", "admin@test.com"));
        verifyNoInteractions(emailPort);
        verifyNoInteractions(auditService);
    }

    @Test
    void transition_emailFailureDoesNotAbortTransaction() {
        TournamentEvent event = publishedEvent(42L);
        Team team = team(7L, "Hawks");
        User headCoach = User.builder().id(55L).email("head@test.com").firstName("Morgan").build();
        TeamStaff staff = TeamStaff.builder().id(11L).user(headCoach).team(team)
                .role(TeamStaffRole.HEAD_COACH).build();
        EventRegistration reg = EventRegistration.builder()
                .id(100L).event(event).team(team)
                .status("PENDING").paymentStatus("UNPAID")
                .registeredAt(LocalDateTime.now()).build();
        reg.setRegistrationPlayers(List.of());

        when(registrationRepository.findById(100L)).thenReturn(Optional.of(reg));
        when(userService.findByEmail("admin@test.com")).thenReturn(admin());
        when(teamStaffRepository.findByTeamIdAndRoleWithUser(7L, TeamStaffRole.HEAD_COACH))
                .thenReturn(List.of(staff));
        ArgumentCaptor<EventRegistration> captor = ArgumentCaptor.forClass(EventRegistration.class);
        when(registrationRepository.save(captor.capture())).thenAnswer(inv -> inv.getArgument(0));
        doThrow(new RuntimeException("smtp down"))
                .when(emailPort).sendTeamRegistrationNotice(anyString(), anyString(), anyString(), anyString(), anyString());

        assertDoesNotThrow(() -> handler.transition(100L, "ACCEPTED", "admin@test.com"));
        assertEquals("ACCEPTED", captor.getValue().getStatus());
    }

    @Test
    void transition_emailFailure_writesEmailFailedAuditEntry() {
        TournamentEvent event = publishedEvent(42L);
        Team team = team(7L, "Hawks");
        User headCoach = User.builder().id(55L).email("head@test.com").firstName("Morgan").build();
        TeamStaff staff = TeamStaff.builder().id(11L).user(headCoach).team(team)
                .role(TeamStaffRole.HEAD_COACH).build();
        EventRegistration reg = EventRegistration.builder()
                .id(100L).event(event).team(team)
                .status("PENDING").paymentStatus("UNPAID")
                .registeredAt(LocalDateTime.now()).build();
        reg.setRegistrationPlayers(List.of());

        when(registrationRepository.findById(100L)).thenReturn(Optional.of(reg));
        when(userService.findByEmail("admin@test.com")).thenReturn(admin());
        when(registrationRepository.save(any(EventRegistration.class))).thenAnswer(inv -> inv.getArgument(0));
        when(teamStaffRepository.findByTeamIdAndRoleWithUser(7L, TeamStaffRole.HEAD_COACH))
                .thenReturn(List.of(staff));
        doThrow(new RuntimeException("smtp down"))
                .when(emailPort).sendTeamRegistrationNotice(anyString(), anyString(), anyString(), anyString(), anyString());

        handler.transition(100L, "ACCEPTED", "admin@test.com");

        verify(auditService).logAction(
                eq("EVENT_REGISTRATIONS"),
                eq(100L),
                eq("EMAIL_FAILED"),
                isNull(),
                any(),
                anyString());
    }

    // ========== cancel ==========

    @Test
    void cancel_sameAsTransitionToCancelled() {
        EventRegistration reg = EventRegistration.builder()
                .id(100L).event(publishedEvent(42L)).team(team(7L, "Hawks"))
                .status("PENDING").paymentStatus("UNPAID")
                .registeredAt(LocalDateTime.now()).build();
        reg.setRegistrationPlayers(List.of());

        User coach = coach("coach@test.com");
        TeamStaff staff = TeamStaff.builder().user(coach).team(reg.getTeam()).build();
        when(registrationRepository.findById(100L)).thenReturn(Optional.of(reg));
        when(userService.findByEmail("coach@test.com")).thenReturn(coach);
        when(teamStaffRepository.findByUserIdAndTeamId(1L, 7L)).thenReturn(Optional.of(staff));

        ArgumentCaptor<EventRegistration> captor = ArgumentCaptor.forClass(EventRegistration.class);
        when(registrationRepository.save(captor.capture())).thenAnswer(inv -> inv.getArgument(0));

        handler.cancel(100L, "coach@test.com");

        assertEquals("CANCELLED", captor.getValue().getStatus());
    }

    // ========== find/list ==========

    @Test
    void find_returnsEmptyForMissingId() {
        when(registrationRepository.findById(999L)).thenReturn(Optional.empty());
        assertTrue(handler.find(999L).isEmpty());
    }

    @Test
    void listForEvent_mapsAllRegistrationsToTeamViews() {
        TournamentEvent event = publishedEvent(42L);
        Team team1 = team(7L, "Hawks");
        Team team2 = team(8L, "Falcons");
        EventRegistration r1 = EventRegistration.builder()
                .id(1L).event(event).team(team1).status("PENDING").paymentStatus("UNPAID")
                .registeredAt(LocalDateTime.now()).build();
        r1.setRegistrationPlayers(List.of());
        EventRegistration r2 = EventRegistration.builder()
                .id(2L).event(event).team(team2).status("ACCEPTED").paymentStatus("PAID")
                .registeredAt(LocalDateTime.now()).build();
        r2.setRegistrationPlayers(List.of());

        when(registrationRepository.findByEventId(42L)).thenReturn(List.of(r1, r2));

        List<RegistrationView.TeamView> views = handler.listForEvent(42L);
        assertEquals(2, views.size());
        assertEquals("Hawks", views.get(0).teamName());
        assertEquals("Falcons", views.get(1).teamName());
    }

    @Test
    void listForTeam_requiresManagedTeam() {
        when(userService.findByEmail("coach@test.com")).thenReturn(coach("coach@test.com"));
        when(teamStaffRepository.findByUserIdAndTeamId(1L, 7L)).thenReturn(Optional.empty());

        assertThrows(AccessDeniedException.class, () -> handler.listForTeam(7L, "coach@test.com"));
    }

    @Test
    void count_returnsRepoCount() {
        when(registrationRepository.countByEventId(42L)).thenReturn(17L);
        assertEquals(17L, handler.countForEvent(42L));
    }
}
