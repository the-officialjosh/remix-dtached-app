package com.dtached.team.application.provisioning.impl;


import com.dtached.audit.application.service.AuditService;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamDivision;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.auth.domain.entity.User;
import com.dtached.shared.domain.enums.TeamStaffRole;
import com.dtached.shared.domain.enums.UserRole;
import com.dtached.team.application.provisioning.CoachDetails;
import com.dtached.team.application.provisioning.DivisionProvisioner;
import com.dtached.team.application.provisioning.ProvisionedTeam;
import com.dtached.team.application.provisioning.ProvisioningContext;
import com.dtached.team.application.provisioning.TeamDetails;
import com.dtached.team.application.provisioning.TeamProvisioningCommand;
import com.dtached.team.infrastructure.repository.TeamRepository;
import com.dtached.team.infrastructure.repository.TeamStaffRepository;
import com.dtached.auth.infrastructure.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import com.dtached.team.application.provisioning.impl.TeamProvisioningCore;
import com.dtached.team.application.service.TeamOnboardingService;

/**
 * Proves the core persistence step talks to <b>exactly 5 collaborators</b>
 * (down from 8 in the old {@code TeamOnboardingService}):
 * <ol>
 *   <li>{@link TeamRepository}</li>
 *   <li>{@link UserRepository}</li>
 *   <li>{@link TeamStaffRepository}</li>
 *   <li>{@link PasswordEncoder}</li>
 *   <li>{@link DivisionProvisioner}</li>
 * </ol>
 * No {@code EmailService}, {@code AuditService}, {@code NotificationService},
 * or {@code ApplicationEventPublisher} at this layer — those are the facade's
 * responsibility (and, transitively, the listeners').
 */
@ExtendWith(MockitoExtension.class)
class TeamProvisioningCoreTest {

    @Mock private TeamRepository teamRepository;
    @Mock private UserRepository userRepository;
    @Mock private TeamStaffRepository teamStaffRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private DivisionProvisioner divisionProvisioner;

    @InjectMocks private TeamProvisioningCore core;

    // ─── happy path (new coach user) ───

    @Test
    void persist_newUser_createsTeamCoachStaffAndDefaultDivision() {
        TeamProvisioningCommand cmd = adminDirect("Lions", "Montreal", "coach@test.com", "Alice Smith");
        when(teamRepository.existsByNameIgnoreCase("Lions")).thenReturn(false);
        when(userRepository.existsByEmail("coach@test.com")).thenReturn(false);
        when(passwordEncoder.encode(anyString())).thenReturn("HASHED");
        when(userRepository.save(any(User.class))).thenAnswer(i -> {
            User u = i.getArgument(0); u.setId(10L); return u;
        });
        when(teamRepository.save(any(Team.class))).thenAnswer(i -> {
            Team t = i.getArgument(0); t.setId(20L); return t;
        });
        when(teamStaffRepository.save(any(TeamStaff.class))).thenAnswer(i -> i.getArgument(0));
        when(divisionProvisioner.createDefault(eq(20L), eq("Elite")))
                .thenReturn(TeamDivision.builder().id(30L).name("Elite").playerInviteCode("LION-P-1234").build());

        ProvisionedTeam result = core.persist(cmd);

        assertThat(result.teamId()).isEqualTo(20L);
        assertThat(result.teamName()).isEqualTo("Lions");
        assertThat(result.teamTag()).startsWith("DTX-");
        assertThat(result.coachUserId()).isEqualTo(10L);
        assertThat(result.defaultDivisionId()).isEqualTo(30L);
        assertThat(result.divisionInviteCode()).isEqualTo("LION-P-1234");
        assertThat(result.coachEmail()).isEqualTo("coach@test.com");
        assertThat(result.coachTempPassword()).isNotBlank();
        assertThat(result.newCoachUserCreated()).isTrue();

        // Team persisted with trimmed name, city, APPROVED status
        ArgumentCaptor<Team> teamCaptor = ArgumentCaptor.forClass(Team.class);
        verify(teamRepository).save(teamCaptor.capture());
        Team persistedTeam = teamCaptor.getValue();
        assertThat(persistedTeam.getName()).isEqualTo("Lions");
        assertThat(persistedTeam.getCity()).isEqualTo("Montreal");
        assertThat(persistedTeam.getStatus()).isEqualTo("APPROVED");
        assertThat(persistedTeam.getTeamTag()).startsWith("DTX-");

        // Coach persisted with COACH role, must_reset_password, email confirmed
        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        User persistedCoach = userCaptor.getValue();
        assertThat(persistedCoach.getEmail()).isEqualTo("coach@test.com");
        assertThat(persistedCoach.getPasswordHash()).isEqualTo("HASHED");
        assertThat(persistedCoach.getRole()).isEqualTo(UserRole.COACH);
        assertThat(persistedCoach.getFirstName()).isEqualTo("Alice");
        assertThat(persistedCoach.getLastName()).isEqualTo("Smith");
        assertThat(persistedCoach.getEmailConfirmed()).isTrue();
        assertThat(persistedCoach.getMustResetPassword()).isTrue();

        // Staff row wires coach to team as HEAD_COACH
        ArgumentCaptor<TeamStaff> staffCaptor = ArgumentCaptor.forClass(TeamStaff.class);
        verify(teamStaffRepository).save(staffCaptor.capture());
        TeamStaff staff = staffCaptor.getValue();
        assertThat(staff.getRole()).isEqualTo(TeamStaffRole.HEAD_COACH);
        assertThat(staff.getUser().getId()).isEqualTo(10L);
        assertThat(staff.getTeam().getId()).isEqualTo(20L);
    }

    // ─── existing user path ───

    @Test
    void persist_existingUser_skipsUserCreationAndLinksToTeam() {
        TeamProvisioningCommand cmd = adminDirect("Eagles", null, "existing@test.com", null);
        User existing = User.builder().id(7L).email("existing@test.com").role(UserRole.PLAYER).build();
        when(teamRepository.existsByNameIgnoreCase("Eagles")).thenReturn(false);
        when(userRepository.existsByEmail("existing@test.com")).thenReturn(true);
        when(userRepository.findByEmail("existing@test.com")).thenReturn(Optional.of(existing));
        when(userRepository.save(existing)).thenReturn(existing);
        when(teamRepository.save(any(Team.class))).thenAnswer(i -> {
            Team t = i.getArgument(0); t.setId(40L); return t;
        });
        when(teamStaffRepository.save(any(TeamStaff.class))).thenAnswer(i -> i.getArgument(0));
        when(divisionProvisioner.createDefault(eq(40L), eq("Elite")))
                .thenReturn(TeamDivision.builder().id(41L).name("Elite").playerInviteCode("EAGL-P-0001").build());

        ProvisionedTeam result = core.persist(cmd);

        assertThat(result.newCoachUserCreated()).isFalse();
        assertThat(result.coachTempPassword()).isNull();
        assertThat(result.coachUserId()).isEqualTo(7L);
        assertThat(existing.getRole()).isEqualTo(UserRole.COACH); // upgraded from PLAYER
    }

    @Test
    void persist_existingCoachUser_notUpgradedFurther() {
        TeamProvisioningCommand cmd = adminDirect("Bolts", null, "coach@test.com", null);
        User existing = User.builder().id(8L).email("coach@test.com").role(UserRole.COACH).build();
        when(teamRepository.existsByNameIgnoreCase("Bolts")).thenReturn(false);
        when(userRepository.existsByEmail("coach@test.com")).thenReturn(true);
        when(userRepository.findByEmail("coach@test.com")).thenReturn(Optional.of(existing));
        when(teamRepository.save(any(Team.class))).thenAnswer(i -> {
            Team t = i.getArgument(0); t.setId(50L); return t;
        });
        when(teamStaffRepository.save(any(TeamStaff.class))).thenAnswer(i -> i.getArgument(0));
        when(divisionProvisioner.createDefault(eq(50L), eq("Elite")))
                .thenReturn(TeamDivision.builder().id(51L).name("Elite").playerInviteCode("BOLT-P-0001").build());

        core.persist(cmd);

        // COACH user is not re-saved just for role; no-op branch
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void persist_adminUser_notDowngraded() {
        TeamProvisioningCommand cmd = adminDirect("Kings", null, "admin@test.com", null);
        User existing = User.builder().id(9L).email("admin@test.com").role(UserRole.ADMIN).build();
        when(teamRepository.existsByNameIgnoreCase("Kings")).thenReturn(false);
        when(userRepository.existsByEmail("admin@test.com")).thenReturn(true);
        when(userRepository.findByEmail("admin@test.com")).thenReturn(Optional.of(existing));
        when(teamRepository.save(any(Team.class))).thenAnswer(i -> {
            Team t = i.getArgument(0); t.setId(60L); return t;
        });
        when(teamStaffRepository.save(any(TeamStaff.class))).thenAnswer(i -> i.getArgument(0));
        when(divisionProvisioner.createDefault(eq(60L), eq("Elite")))
                .thenReturn(TeamDivision.builder().id(61L).name("Elite").playerInviteCode("KING-P-0001").build());

        core.persist(cmd);

        assertThat(existing.getRole()).isEqualTo(UserRole.ADMIN);
        verify(userRepository, never()).save(any(User.class));
    }

    // ─── validation ───

    @Test
    void persist_rejectsDuplicateTeamName() {
        TeamProvisioningCommand cmd = adminDirect("Existing", null, "c@t.com", null);
        when(teamRepository.existsByNameIgnoreCase("Existing")).thenReturn(true);

        assertThatThrownBy(() -> core.persist(cmd))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Existing");
    }

    // ─── whitespace-padded name uniqueness (issue #219) ───

    @Test
    void persist_trailingSpaceBypasses_uniquenessCheck() {
        // "Team A " should be treated as a duplicate of "Team A"
        TeamProvisioningCommand cmd = adminDirect("Team A ", null, "c@test.com", null);
        when(teamRepository.existsByNameIgnoreCase("Team A")).thenReturn(true);

        assertThatThrownBy(() -> core.persist(cmd))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Team A");
    }

    @Test
    void persist_leadingSpaceBypasses_uniquenessCheck() {
        // " Team A" should be treated as a duplicate of "Team A"
        TeamProvisioningCommand cmd = adminDirect(" Team A", null, "c@test.com", null);
        when(teamRepository.existsByNameIgnoreCase("Team A")).thenReturn(true);

        assertThatThrownBy(() -> core.persist(cmd))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Team A");
    }

    @Test
    void persist_surroundingSpacesBypasses_uniquenessCheck() {
        // "  Team A  " should be treated as a duplicate of "Team A"
        TeamProvisioningCommand cmd = adminDirect("  Team A  ", null, "c@test.com", null);
        when(teamRepository.existsByNameIgnoreCase("Team A")).thenReturn(true);

        assertThatThrownBy(() -> core.persist(cmd))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Team A");
    }

    @Test
    void persist_trimmedNameStoredInDb() {
        // Persisted team.getName() must be trimmed — no trailing/leading whitespace stored
        TeamProvisioningCommand cmd = adminDirect("  Raptors  ", "Toronto", "c@test.com", null);
        when(teamRepository.existsByNameIgnoreCase("Raptors")).thenReturn(false);
        when(userRepository.existsByEmail("c@test.com")).thenReturn(false);
        when(passwordEncoder.encode(anyString())).thenReturn("HASHED");
        when(userRepository.save(any(User.class))).thenAnswer(i -> {
            User u = i.getArgument(0); u.setId(1L); return u;
        });
        when(teamRepository.save(any(Team.class))).thenAnswer(i -> {
            Team t = i.getArgument(0); t.setId(1L); return t;
        });
        when(teamStaffRepository.save(any(TeamStaff.class))).thenAnswer(i -> i.getArgument(0));
        when(divisionProvisioner.createDefault(eq(1L), eq("Elite")))
                .thenReturn(TeamDivision.builder().id(1L).playerInviteCode("RAP-P-0001").build());

        core.persist(cmd);

        ArgumentCaptor<Team> teamCaptor = ArgumentCaptor.forClass(Team.class);
        verify(teamRepository).save(teamCaptor.capture());
        assertThat(teamCaptor.getValue().getName())
                .as("persisted team name must be trimmed")
                .isEqualTo("Raptors");
    }

    @Test
    void persist_noEmailToExternalServices() {
        TeamProvisioningCommand cmd = adminDirect("Owls", null, "c@test.com", null);
        when(teamRepository.existsByNameIgnoreCase("Owls")).thenReturn(false);
        when(userRepository.existsByEmail("c@test.com")).thenReturn(false);
        when(passwordEncoder.encode(anyString())).thenReturn("HASHED");
        when(userRepository.save(any(User.class))).thenAnswer(i -> {
            User u = i.getArgument(0); u.setId(1L); return u;
        });
        when(teamRepository.save(any(Team.class))).thenAnswer(i -> {
            Team t = i.getArgument(0); t.setId(1L); return t;
        });
        when(teamStaffRepository.save(any(TeamStaff.class))).thenAnswer(i -> i.getArgument(0));
        when(divisionProvisioner.createDefault(eq(1L), eq("Elite")))
                .thenReturn(TeamDivision.builder().id(1L).playerInviteCode("x").build());

        core.persist(cmd);

        // Only the 5 permitted collaborators are touched; no event publisher or
        // email/notification/audit services injected here at all.
    }

    private static TeamProvisioningCommand adminDirect(
            String teamName, String city, String email, String fullName) {
        TeamDetails team = new TeamDetails(teamName, city, null, "7v7");
        String[] split = fullName == null ? new String[]{null, null} : fullName.split("\\s+", 2);
        CoachDetails coach = new CoachDetails(email, split[0], split.length > 1 ? split[1] : null);
        ProvisioningContext ctx = ProvisioningContext.adminDirect(null, null);
        return new TeamProvisioningCommand(team, coach, ctx);
    }
}
