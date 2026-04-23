package com.dtached.registration.application.service;
import com.dtached.registration.domain.entity.EventRegistration;
import com.dtached.registration.domain.entity.EventRegistrationPlayer;
import com.dtached.player.domain.entity.Player;
import com.dtached.registration.domain.entity.PlayerEventRegistration;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.auth.domain.entity.User;
import com.dtached.registration.infrastructure.repository.EventRegistrationPlayerRepository;
import com.dtached.registration.infrastructure.repository.EventRegistrationRepository;
import com.dtached.registration.infrastructure.repository.PlayerEventRegistrationRepository;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.team.infrastructure.repository.TeamDivisionRepository;
import com.dtached.team.infrastructure.repository.TeamRepository;
import com.dtached.team.infrastructure.repository.TeamStaffRepository;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.registration.domain.entity.EventRegistration;
import com.dtached.registration.domain.entity.EventRegistrationPlayer;
import com.dtached.registration.domain.entity.PlayerEventRegistration;
import com.dtached.registration.domain.value.RegistrationCounts;
import com.dtached.registration.domain.value.RegistrationHandle;
import com.dtached.registration.domain.value.RegistrationIntent;
import com.dtached.registration.domain.value.RegistrationView;
import com.dtached.registration.infrastructure.repository.EventRegistrationPlayerRepository;
import com.dtached.registration.infrastructure.repository.EventRegistrationRepository;
import com.dtached.registration.infrastructure.repository.PlayerEventRegistrationRepository;

import com.dtached.event.domain.entity.*;
import com.dtached.shared.domain.enums.UserRole;
import com.dtached.registration.port.RegistrationEventContext;
import com.dtached.registration.port.RegistrationEventContextPort;
import com.dtached.audit.application.service.AuditService;
import com.dtached.notification.port.EmailPort;
import com.dtached.team.application.service.TeamAuthorizationHelper;
import com.dtached.auth.application.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import com.dtached.auth.domain.entity.User;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.team.infrastructure.repository.TeamDivisionRepository;
import com.dtached.team.infrastructure.repository.TeamRepository;
import com.dtached.team.infrastructure.repository.TeamStaffRepository;
import com.dtached.player.domain.entity.Player;
import com.dtached.player.infrastructure.repository.PlayerRepository;

/**
 * Dispatch + cross-model merge tests for RegistrationService.
 * Handler-level behaviour is covered by their own tests; this class focuses on:
 * - sealed-intent dispatch correctness
 * - RegistrationHandle routing
 * - listForUser dedup between team-assigned and individual registrations
 */
@ExtendWith(MockitoExtension.class)
class RegistrationServiceTest {

    @Mock private RegistrationEventContextPort eventContextPort;
    @Mock private EventRegistrationRepository registrationRepository;
    @Mock private EventRegistrationPlayerRepository eventRegPlayerRepository;
    @Mock private PlayerEventRegistrationRepository playerRegRepository;
    @Mock private PlayerRepository playerRepository;
    @Mock private UserRepository userRepository;
    @Mock private UserService userService;
    @Mock private TeamRepository teamRepository;
    @Mock private TeamStaffRepository teamStaffRepository;
    @Mock private TeamDivisionRepository teamDivisionRepository;
    @Mock private EmailPort emailPort;
    @Mock private AuditService auditService;

    private RegistrationService service;

    @BeforeEach
    void setUp() {
        TeamAuthorizationHelper authHelper = new TeamAuthorizationHelper(teamStaffRepository, teamDivisionRepository, userService);
        TeamRegistrationHandler teamHandler = new TeamRegistrationHandler(
                eventContextPort, registrationRepository,
                eventRegPlayerRepository, playerRepository,
                teamRepository, teamStaffRepository, authHelper,
                emailPort, auditService);
        IndividualRegistrationHandler individualHandler = new IndividualRegistrationHandler(
                eventContextPort, playerRegRepository,
                playerRepository, authHelper, emailPort, auditService);
        service = new RegistrationService(teamHandler, individualHandler, userRepository, playerRepository);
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

    // ========== register dispatch ==========

    @Test
    void register_teamIntent_returnsTeamView() {
        TournamentEvent event = publishedEvent(42L);
        User coach = coach("coach@test.com");
        Team team = Team.builder().id(7L).name("Hawks").build();
        TeamStaff staff = TeamStaff.builder().user(coach).team(team).build();

        when(eventContextPort.loadForRegistration(42L, null, null))
                .thenReturn(new RegistrationEventContext(event, null, null));
        when(userService.findByEmail("coach@test.com")).thenReturn(coach);
        when(teamStaffRepository.findByUserIdAndTeamId(1L, 7L)).thenReturn(Optional.of(staff));
        when(registrationRepository.findByEventIdAndTeamId(42L, 7L)).thenReturn(Optional.empty());
        when(registrationRepository.countByEventId(42L)).thenReturn(0L);
        when(registrationRepository.save(any(EventRegistration.class))).thenAnswer(inv -> {
            EventRegistration r = inv.getArgument(0);
            r.setId(100L); r.setRegisteredAt(LocalDateTime.now()); return r;
        });

        RegistrationView view = service.register(
                new RegistrationIntent.TeamIntent(42L, 7L, null, null, List.of(), 0, null),
                "coach@test.com");

        assertInstanceOf(RegistrationView.TeamView.class, view);
        assertEquals(RegistrationView.Kind.TEAM, view.kind());
    }

    @Test
    void register_individualIntent_returnsIndividualView() {
        TournamentEvent event = publishedEvent(42L);
        User user = User.builder().id(77L).email("jane@test.com").role(UserRole.PLAYER)
                .firstName("Jane").build();

        when(eventContextPort.loadForRegistration(42L, null, null))
                .thenReturn(new RegistrationEventContext(event, null, null));
        when(userService.findByEmail("jane@test.com")).thenReturn(user);
        when(playerRegRepository.findByEventIdAndUserId(42L, 77L)).thenReturn(Optional.empty());
        when(playerRepository.findFirstByUserId(77L)).thenReturn(Optional.empty());
        when(playerRegRepository.save(any(PlayerEventRegistration.class))).thenAnswer(inv -> {
            PlayerEventRegistration r = inv.getArgument(0);
            r.setId(500L); r.setRegisteredAt(LocalDateTime.now()); return r;
        });

        RegistrationView view = service.register(
                new RegistrationIntent.IndividualIntent(42L, null, null, "L", "M", null, null, false, null, null),
                "jane@test.com");

        assertInstanceOf(RegistrationView.IndividualView.class, view);
        assertEquals(RegistrationView.Kind.INDIVIDUAL, view.kind());
    }

    // ========== handle routing ==========

    @Test
    void find_teamHandle_looksUpTeamRegistration() {
        EventRegistration reg = EventRegistration.builder()
                .id(100L).event(publishedEvent(42L))
                .team(Team.builder().id(7L).name("Hawks").build())
                .status("PENDING").paymentStatus("UNPAID")
                .registeredAt(LocalDateTime.now()).build();
        reg.setRegistrationPlayers(List.of());
        when(registrationRepository.findById(100L)).thenReturn(Optional.of(reg));

        Optional<RegistrationView> view = service.find(RegistrationHandle.team(100L));

        assertTrue(view.isPresent());
        assertEquals(RegistrationView.Kind.TEAM, view.get().kind());
    }

    @Test
    void find_individualHandle_looksUpPlayerRegistration() {
        PlayerEventRegistration reg = PlayerEventRegistration.builder()
                .id(500L).event(publishedEvent(42L))
                .user(User.builder().id(77L).firstName("Jane").build())
                .status("PENDING").paymentStatus("TEAM_MANAGED")
                .registeredAt(LocalDateTime.now()).build();
        when(playerRegRepository.findById(500L)).thenReturn(Optional.of(reg));

        Optional<RegistrationView> view = service.find(RegistrationHandle.individual(500L));

        assertTrue(view.isPresent());
        assertEquals(RegistrationView.Kind.INDIVIDUAL, view.get().kind());
    }

    // ========== listForUser: cross-model merge ==========

    @Test
    void listForUser_mergesIndividualAndTeamAssignedViews() {
        TournamentEvent event1 = publishedEvent(42L);
        TournamentEvent event2 = publishedEvent(43L);
        event2.setName("Fall Classic");
        User user = User.builder().id(77L).email("jane@test.com").firstName("Jane").build();
        Player player = Player.builder().id(101L).user(user).build();

        // Individual registration for event 42
        PlayerEventRegistration indReg = PlayerEventRegistration.builder()
                .id(500L).event(event1).user(user)
                .status("PENDING").paymentStatus("TEAM_MANAGED")
                .registeredAt(LocalDateTime.now()).build();

        // Team-assigned slot for event 43
        Team team = Team.builder().id(7L).name("Hawks").build();
        EventRegistration teamReg = EventRegistration.builder()
                .id(200L).event(event2).team(team)
                .status("ACCEPTED").paymentStatus("UNPAID")
                .registeredAt(LocalDateTime.now()).build();
        EventRegistrationPlayer slot = EventRegistrationPlayer.builder()
                .id(999L).eventRegistration(teamReg).player(player)
                .cardCoveragePurchased(false).build();

        when(userRepository.findByEmail("jane@test.com")).thenReturn(Optional.of(user));
        when(playerRegRepository.findByUserId(77L)).thenReturn(List.of(indReg));
        when(playerRepository.findFirstByUserId(77L)).thenReturn(Optional.of(player));
        when(eventRegPlayerRepository.findByPlayerId(101L)).thenReturn(List.of(slot));

        List<RegistrationView> views = service.listForUser("jane@test.com");

        assertEquals(2, views.size());
        assertEquals(RegistrationView.Kind.INDIVIDUAL, views.get(0).kind());
        assertEquals(RegistrationView.Kind.TEAM_ASSIGNED, views.get(1).kind());
    }

    @Test
    void listForUser_dedupesSameEventPreferringIndividual() {
        TournamentEvent event = publishedEvent(42L);
        User user = User.builder().id(77L).email("jane@test.com").firstName("Jane").build();
        Player player = Player.builder().id(101L).user(user).build();

        PlayerEventRegistration indReg = PlayerEventRegistration.builder()
                .id(500L).event(event).user(user)
                .status("PENDING").paymentStatus("TEAM_MANAGED")
                .registeredAt(LocalDateTime.now()).build();
        Team team = Team.builder().id(7L).name("Hawks").build();
        EventRegistration teamReg = EventRegistration.builder()
                .id(200L).event(event).team(team)
                .status("ACCEPTED").paymentStatus("UNPAID")
                .registeredAt(LocalDateTime.now()).build();
        EventRegistrationPlayer slot = EventRegistrationPlayer.builder()
                .id(999L).eventRegistration(teamReg).player(player)
                .cardCoveragePurchased(false).build();

        when(userRepository.findByEmail("jane@test.com")).thenReturn(Optional.of(user));
        when(playerRegRepository.findByUserId(77L)).thenReturn(List.of(indReg));
        when(playerRepository.findFirstByUserId(77L)).thenReturn(Optional.of(player));
        when(eventRegPlayerRepository.findByPlayerId(101L)).thenReturn(List.of(slot));

        List<RegistrationView> views = service.listForUser("jane@test.com");

        // Only one entry for event 42; individual wins.
        assertEquals(1, views.size());
        assertEquals(RegistrationView.Kind.INDIVIDUAL, views.get(0).kind());
    }

    @Test
    void listForUser_returnsEmptyForUnknownUser() {
        when(userRepository.findByEmail("ghost@test.com")).thenReturn(Optional.empty());
        assertTrue(service.listForUser("ghost@test.com").isEmpty());
    }

    // ========== count ==========

    @Test
    void count_aggregatesTeamAndIndividualCounts() {
        when(registrationRepository.countByEventId(42L)).thenReturn(5L);
        when(playerRegRepository.countByEventId(42L)).thenReturn(8L);

        RegistrationCounts c = service.count(42L);

        assertEquals(5, c.teams());
        assertEquals(8, c.individuals());
        assertEquals(13, c.total());
    }

    // ========== transition dispatch ==========

    @Test
    void transition_teamHandle_dispatchesToTeamHandler() {
        EventRegistration reg = EventRegistration.builder()
                .id(100L).event(publishedEvent(42L))
                .team(Team.builder().id(7L).name("Hawks").build())
                .status("PENDING").paymentStatus("UNPAID")
                .registeredAt(LocalDateTime.now()).build();
        reg.setRegistrationPlayers(List.of());

        when(registrationRepository.findById(100L)).thenReturn(Optional.of(reg));
        when(userService.findByEmail("admin@test.com")).thenReturn(admin());
        when(registrationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        RegistrationView view = service.transition(RegistrationHandle.team(100L), "ACCEPTED", "admin@test.com");

        assertEquals(RegistrationView.Kind.TEAM, view.kind());
        assertEquals("ACCEPTED", view.status());
    }

    @Test
    void transition_individualHandle_dispatchesToIndividualHandler() {
        PlayerEventRegistration reg = PlayerEventRegistration.builder()
                .id(500L).event(publishedEvent(42L))
                .user(User.builder().id(77L).firstName("Jane").build())
                .hasTeam(false)
                .status("PENDING").paymentStatus("TEAM_MANAGED")
                .registeredAt(LocalDateTime.now()).build();

        when(playerRegRepository.findById(500L)).thenReturn(Optional.of(reg));
        when(userService.findByEmail("admin@test.com")).thenReturn(admin());
        when(playerRegRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        RegistrationView view = service.transition(RegistrationHandle.individual(500L), "ACCEPTED", "admin@test.com");

        assertEquals(RegistrationView.Kind.INDIVIDUAL, view.kind());
        assertEquals("ACCEPTED", view.status());
    }

    // ========== findTeamRegistration ==========

    @Test
    void findTeamRegistration_coachOwnsTeam_returnsView() {
        TournamentEvent event = publishedEvent(42L);
        User coachUser = coach("coach@test.com");
        Team team = Team.builder().id(7L).name("Hawks").build();
        TeamStaff staff = TeamStaff.builder().user(coachUser).team(team).build();
        EventRegistration reg = EventRegistration.builder()
                .id(100L).event(event).team(team)
                .status("PENDING").paymentStatus("UNPAID")
                .registeredAt(LocalDateTime.now()).build();
        reg.setRegistrationPlayers(List.of());

        when(userService.findByEmail("coach@test.com")).thenReturn(coachUser);
        when(teamStaffRepository.findByUserIdAndTeamId(1L, 7L)).thenReturn(Optional.of(staff));
        when(registrationRepository.findByEventIdAndTeamId(42L, 7L)).thenReturn(Optional.of(reg));

        Optional<RegistrationView.TeamView> result = service.findTeamRegistration(42L, 7L, "coach@test.com");

        assertTrue(result.isPresent());
        assertEquals(100L, result.get().id());
        assertEquals(42L, result.get().eventId());
        assertEquals(RegistrationView.Kind.TEAM, result.get().kind());
        // The repository should have been called exactly once — no N+1 scan.
        verify(registrationRepository, times(1)).findByEventIdAndTeamId(42L, 7L);
        verify(registrationRepository, never()).findByTeamId(any());
    }

    @Test
    void findTeamRegistration_adminBypassesOwnershipCheck_returnsView() {
        TournamentEvent event = publishedEvent(42L);
        Team team = Team.builder().id(7L).name("Hawks").build();
        EventRegistration reg = EventRegistration.builder()
                .id(100L).event(event).team(team)
                .status("PENDING").paymentStatus("UNPAID")
                .registeredAt(LocalDateTime.now()).build();
        reg.setRegistrationPlayers(List.of());

        when(userService.findByEmail("admin@test.com")).thenReturn(admin());
        when(registrationRepository.findByEventIdAndTeamId(42L, 7L)).thenReturn(Optional.of(reg));

        Optional<RegistrationView.TeamView> result = service.findTeamRegistration(42L, 7L, "admin@test.com");

        assertTrue(result.isPresent());
        // teamStaffRepository must NOT be consulted for admins.
        verify(teamStaffRepository, never()).findByUserIdAndTeamId(any(), any());
    }

    @Test
    void findTeamRegistration_principalNotOnTeam_throwsAccessDenied() {
        User stranger = User.builder().id(55L).email("stranger@test.com").role(UserRole.COACH).build();
        when(userService.findByEmail("stranger@test.com")).thenReturn(stranger);
        when(teamStaffRepository.findByUserIdAndTeamId(55L, 7L)).thenReturn(Optional.empty());

        assertThrows(org.springframework.security.access.AccessDeniedException.class,
                () -> service.findTeamRegistration(42L, 7L, "stranger@test.com"));

        // Repository must NOT be called when auth fails.
        verify(registrationRepository, never()).findByEventIdAndTeamId(any(), any());
    }

    @Test
    void findTeamRegistration_teamNotRegisteredForEvent_returnsEmpty() {
        TournamentEvent event = publishedEvent(42L);
        User coachUser = coach("coach@test.com");
        Team team = Team.builder().id(7L).name("Hawks").build();
        TeamStaff staff = TeamStaff.builder().user(coachUser).team(team).build();

        when(userService.findByEmail("coach@test.com")).thenReturn(coachUser);
        when(teamStaffRepository.findByUserIdAndTeamId(1L, 7L)).thenReturn(Optional.of(staff));
        when(registrationRepository.findByEventIdAndTeamId(42L, 7L)).thenReturn(Optional.empty());

        Optional<RegistrationView.TeamView> result = service.findTeamRegistration(42L, 7L, "coach@test.com");

        assertTrue(result.isEmpty());
    }

    // ========== listForEvent cross-model ==========

    @Test
    void listForEvent_returnsBothTeamAndIndividualViews() {
        TournamentEvent event = publishedEvent(42L);
        Team team = Team.builder().id(7L).name("Hawks").build();
        User user = User.builder().id(77L).firstName("Jane").build();
        EventRegistration r1 = EventRegistration.builder()
                .id(1L).event(event).team(team).status("PENDING").paymentStatus("UNPAID")
                .registeredAt(LocalDateTime.now()).build();
        r1.setRegistrationPlayers(List.of());
        PlayerEventRegistration r2 = PlayerEventRegistration.builder()
                .id(2L).event(event).user(user).status("PENDING").paymentStatus("TEAM_MANAGED")
                .registeredAt(LocalDateTime.now()).build();

        when(registrationRepository.findByEventId(42L)).thenReturn(List.of(r1));
        when(playerRegRepository.findByEventId(42L)).thenReturn(List.of(r2));

        List<RegistrationView> views = service.listForEvent(42L);

        assertEquals(2, views.size());
        assertTrue(views.stream().anyMatch(v -> v.kind() == RegistrationView.Kind.TEAM));
        assertTrue(views.stream().anyMatch(v -> v.kind() == RegistrationView.Kind.INDIVIDUAL));
    }
}
