package com.dtached.notification.application.service;

import com.dtached.registration.domain.entity.EventRegistration;
import com.dtached.player.domain.entity.Player;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.auth.domain.entity.User;
import com.dtached.registration.infrastructure.repository.EventRegistrationRepository;
import com.dtached.event.infrastructure.repository.EventRepository;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.team.infrastructure.repository.TeamRepository;
import com.dtached.team.infrastructure.repository.TeamStaffRepository;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.event.domain.entity.*;
import com.dtached.event.infrastructure.repository.*;
import com.dtached.shared.domain.enums.TeamStaffRole;
import com.dtached.registration.domain.entity.EventRegistration;
import com.dtached.registration.infrastructure.repository.EventRegistrationRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import com.dtached.auth.domain.entity.User;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.team.infrastructure.repository.TeamRepository;
import com.dtached.team.infrastructure.repository.TeamStaffRepository;
import com.dtached.player.domain.entity.Player;
import com.dtached.player.infrastructure.repository.PlayerRepository;

/**
 * Unit tests for RecipientResolverService (issue #531).
 * Each bulk-email type is covered; repos are mocked.
 */
@ExtendWith(MockitoExtension.class)
class RecipientResolverServiceTest {

    @Mock private PlayerRepository playerRepository;
    @Mock private UserRepository userRepository;
    @Mock private TeamRepository teamRepository;
    @Mock private TeamStaffRepository teamStaffRepository;
    @Mock private EventRepository eventRepository;
    @Mock private EventRegistrationRepository eventRegistrationRepository;

    @InjectMocks private RecipientResolverService service;

    // ─── Helpers ───

    private User user(long id, String email, String first, String last) {
        User u = new User();
        u.setId(id);
        u.setEmail(email);
        u.setFirstName(first);
        u.setLastName(last);
        return u;
    }

    private Player playerWithUser(User user) {
        Player p = new Player();
        p.setUser(user);
        p.setIsVerified(false);
        return p;
    }

    private TeamStaff headCoach(User user, Team team) {
        TeamStaff ts = new TeamStaff();
        ts.setUser(user);
        ts.setTeam(team);
        ts.setRole(TeamStaffRole.HEAD_COACH);
        return ts;
    }

    private Team team(long id, String name) {
        Team t = new Team();
        t.setId(id);
        t.setName(name);
        return t;
    }

    // ─── incomplete-profiles ───

    @Test
    void resolve_incompleteProfiles_returnsMatchingRecipients() {
        User u = user(1L, "player@test.com", "Alice", "Smith");
        Player p = playerWithUser(u);
        when(playerRepository.findPlayersWithIncompleteProfiles()).thenReturn(List.of(p));

        List<Map<String, Object>> result = service.resolve("incomplete-profiles");

        assertThat(result).hasSize(1);
        assertThat(result.get(0).get("email")).isEqualTo("player@test.com");
        assertThat(result.get(0).get("name")).isEqualTo("Alice Smith");
        assertThat(result.get(0).get("userId")).isEqualTo(1L);
    }

    @Test
    void resolve_incompleteProfiles_filtersNullUsers() {
        Player noUser = new Player();
        noUser.setUser(null);
        when(playerRepository.findPlayersWithIncompleteProfiles()).thenReturn(List.of(noUser));

        assertThat(service.resolve("incomplete-profiles")).isEmpty();
    }

    // ─── free-agents ───

    @Test
    void resolve_freeAgents_returnsMatchingRecipients() {
        User u = user(2L, "free@test.com", "Bob", "Jones");
        Player p = playerWithUser(u);
        when(playerRepository.findByStatus("FREE_AGENT")).thenReturn(List.of(p));

        List<Map<String, Object>> result = service.resolve("free-agents");

        assertThat(result).hasSize(1);
        assertThat(result.get(0).get("email")).isEqualTo("free@test.com");
        assertThat(result.get(0).get("userId")).isEqualTo(2L);
    }

    // ─── payment-reminder ───

    @Test
    void resolve_paymentReminder_returnsUnverifiedPlayers() {
        User u = user(3L, "unverified@test.com", "Carol", "Lee");
        Player unverified = playerWithUser(u);   // isVerified = false (set in helper)
        Player verified = new Player();
        verified.setIsVerified(true);
        verified.setUser(user(4L, "verified@test.com", "Dan", "Kim"));

        when(playerRepository.findAll()).thenReturn(List.of(unverified, verified));

        List<Map<String, Object>> result = service.resolve("payment-reminder");

        assertThat(result).hasSize(1);
        assertThat(result.get(0).get("email")).isEqualTo("unverified@test.com");
    }

    @Test
    void resolve_paymentReminder_treatsNullIsVerifiedAsUnverified() {
        User u = user(5L, "null@test.com", "Eve", "Hart");
        Player nullVerified = new Player();
        nullVerified.setIsVerified(null);
        nullVerified.setUser(u);

        when(playerRepository.findAll()).thenReturn(List.of(nullVerified));

        assertThat(service.resolve("payment-reminder")).hasSize(1);
    }

    // ─── coaches-no-players ───

    @Test
    void resolve_coachesNoPlayers_returnsHeadCoachWithTeamName() {
        Team t = team(10L, "Thunderbolts");
        User coachUser = user(20L, "coach@test.com", "Frank", "Mills");
        TeamStaff coach = headCoach(coachUser, t);

        when(teamRepository.findApprovedTeamsWithNoPlayers()).thenReturn(List.of(t));
        when(teamStaffRepository.findByTeamId(10L)).thenReturn(List.of(coach));

        List<Map<String, Object>> result = service.resolve("coaches-no-players");

        assertThat(result).hasSize(1);
        assertThat(result.get(0).get("email")).isEqualTo("coach@test.com");
        assertThat(result.get(0).get("teamName")).isEqualTo("Thunderbolts");
    }

    @Test
    void resolve_coachesNoPlayers_skipsTeamWithNoHeadCoach() {
        Team t = team(11L, "No Coaches");
        TeamStaff assistant = new TeamStaff();
        assistant.setRole(TeamStaffRole.ASSISTANT_COACH);
        assistant.setUser(user(21L, "asst@test.com", "Gina", "Park"));
        assistant.setTeam(t);

        when(teamRepository.findApprovedTeamsWithNoPlayers()).thenReturn(List.of(t));
        when(teamStaffRepository.findByTeamId(11L)).thenReturn(List.of(assistant));

        assertThat(service.resolve("coaches-no-players")).isEmpty();
    }

    // ─── event-deadline ───

    @Test
    void resolve_eventDeadline_returnsHeadCoachOfRegisteredTeam() {
        TournamentEvent event = new TournamentEvent();
        event.setId(100L);
        event.setName("Spring Cup");
        event.setRegistrationDeadline(LocalDate.now().plusDays(3));

        Team t = team(30L, "Storm");
        EventRegistration reg = new EventRegistration();
        reg.setTeam(t);

        User coachUser = user(40L, "storm@test.com", "Hana", "Cruz");
        TeamStaff coach = headCoach(coachUser, t);

        when(eventRepository.findWithUpcomingDeadline(any(), any())).thenReturn(List.of(event));
        when(eventRegistrationRepository.findByEventId(100L)).thenReturn(List.of(reg));
        when(teamStaffRepository.findByTeamId(30L)).thenReturn(List.of(coach));

        List<Map<String, Object>> result = service.resolve("event-deadline");

        assertThat(result).hasSize(1);
        assertThat(result.get(0).get("email")).isEqualTo("storm@test.com");
        assertThat(result.get(0).get("eventName")).isEqualTo("Spring Cup");
    }

    @Test
    void resolve_eventDeadline_deduplicatesCoachAcrossMultipleEvents() {
        TournamentEvent e1 = new TournamentEvent();
        e1.setId(101L);
        e1.setName("Event A");
        e1.setRegistrationDeadline(LocalDate.now().plusDays(2));

        TournamentEvent e2 = new TournamentEvent();
        e2.setId(102L);
        e2.setName("Event B");
        e2.setRegistrationDeadline(LocalDate.now().plusDays(5));

        Team t = team(31L, "Rockets");
        User coachUser = user(41L, "rockets@test.com", "Ivan", "Moore");
        TeamStaff coach = headCoach(coachUser, t);

        EventRegistration reg1 = new EventRegistration();
        reg1.setTeam(t);
        EventRegistration reg2 = new EventRegistration();
        reg2.setTeam(t);

        when(eventRepository.findWithUpcomingDeadline(any(), any())).thenReturn(List.of(e1, e2));
        when(eventRegistrationRepository.findByEventId(101L)).thenReturn(List.of(reg1));
        when(eventRegistrationRepository.findByEventId(102L)).thenReturn(List.of(reg2));
        when(teamStaffRepository.findByTeamId(31L)).thenReturn(List.of(coach));

        List<Map<String, Object>> result = service.resolve("event-deadline");

        assertThat(result).hasSize(1);
    }

    // ─── Unknown type ───

    @Test
    void resolve_unknownType_throwsIllegalArgumentException() {
        assertThatThrownBy(() -> service.resolve("unknown-type"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("unknown-type");
    }

    // ─── resolveCustomRecipientUsers ───

    @Test
    void resolveCustomRecipientUsers_allPlayers_returnsDistinctUsers() {
        User u = user(50L, "p@test.com", "Jay", "Rowe");
        Player p = playerWithUser(u);
        when(playerRepository.findAll()).thenReturn(List.of(p, p)); // duplicate

        List<User> users = service.resolveCustomRecipientUsers("all-players", null);

        assertThat(users).hasSize(1);
        assertThat(users.get(0).getEmail()).isEqualTo("p@test.com");
    }

    @Test
    void resolveCustomRecipientUsers_allCoaches_returnsHeadCoaches() {
        User u = user(51L, "c@test.com", "Kim", "Stone");
        TeamStaff ts = new TeamStaff();
        ts.setUser(u);
        ts.setRole(TeamStaffRole.HEAD_COACH);
        when(teamStaffRepository.findByRole(TeamStaffRole.HEAD_COACH)).thenReturn(List.of(ts));

        List<User> users = service.resolveCustomRecipientUsers("all-coaches", null);

        assertThat(users).hasSize(1);
        assertThat(users.get(0).getEmail()).isEqualTo("c@test.com");
    }

    @Test
    void resolveCustomRecipientUsers_specific_returnsUsersById() {
        User u = user(52L, "spec@test.com", "Leo", "Vance");
        when(userRepository.findAllById(List.of(52L))).thenReturn(List.of(u));

        List<User> users = service.resolveCustomRecipientUsers("specific", List.of(52L));

        assertThat(users).hasSize(1);
    }

    @Test
    void resolveCustomRecipientUsers_specific_emptyIds_returnsEmpty() {
        assertThat(service.resolveCustomRecipientUsers("specific", List.of())).isEmpty();
        assertThat(service.resolveCustomRecipientUsers("specific", null)).isEmpty();
    }

    // ─── resolveUserById ───

    @Test
    void resolveUserById_found_returnsUser() {
        User u = user(60L, "found@test.com", "Mia", "Bell");
        when(userRepository.findById(60L)).thenReturn(Optional.of(u));

        assertThat(service.resolveUserById(60L).getEmail()).isEqualTo("found@test.com");
    }

    @Test
    void resolveUserById_notFound_throwsIllegalArgumentException() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.resolveUserById(99L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("99");
    }

    // ─── resolveUserByEmail ───

    @Test
    void resolveUserByEmail_found_returnsUser() {
        User u = user(70L, "admin@test.com", "Nat", "Fox");
        when(userRepository.findByEmail("admin@test.com")).thenReturn(Optional.of(u));

        assertThat(service.resolveUserByEmail("admin@test.com").getId()).isEqualTo(70L);
    }

    @Test
    void resolveUserByEmail_notFound_throwsRuntimeException() {
        when(userRepository.findByEmail("gone@test.com")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.resolveUserByEmail("gone@test.com"))
                .isInstanceOf(RuntimeException.class);
    }

    // ─── buildUserName ───

    @Test
    void buildUserName_fullName_returnsFullName() {
        User u = user(1L, "a@b.com", "John", "Doe");
        assertThat(RecipientResolverService.buildUserName(u)).isEqualTo("John Doe");
    }

    @Test
    void buildUserName_nullNames_returnsThere() {
        User u = new User();
        assertThat(RecipientResolverService.buildUserName(u)).isEqualTo("there");
    }
}
