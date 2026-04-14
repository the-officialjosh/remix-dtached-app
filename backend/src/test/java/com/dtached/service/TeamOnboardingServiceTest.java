package com.dtached.service;

import com.dtached.dto.OnboardingResultDTO;
import com.dtached.dto.TeamOnboardingDTO;
import com.dtached.events.TeamProvisioned;
import com.dtached.model.*;
import com.dtached.model.enums.TeamStaffRole;
import com.dtached.model.enums.UserRole;
import com.dtached.repository.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TeamOnboardingServiceTest {

    @Mock private TeamRepository teamRepository;
    @Mock private UserRepository userRepository;
    @Mock private TeamStaffRepository teamStaffRepository;
    @Mock private TeamOnboardingRequestRepository onboardingRequestRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private EmailService emailService;
    @Mock private AuditService auditService;
    @Mock private MembershipService membershipService;
    @Mock private ApplicationEventPublisher events;
    @InjectMocks private TeamOnboardingService service;

    // ─── provisionTeam ───

    @Test
    void provisionTeam_shouldCreateTeamAndCoachAndPublishEvent() {
        TeamOnboardingDTO dto = TeamOnboardingDTO.builder()
                .teamName("Lions").coachEmail("coach@test.com").city("Montreal").build();

        when(teamRepository.existsByNameIgnoreCase("Lions")).thenReturn(false);
        when(userRepository.existsByEmail("coach@test.com")).thenReturn(false);
        when(passwordEncoder.encode(anyString())).thenReturn("hashed");
        when(userRepository.save(any(User.class))).thenAnswer(i -> {
            User u = i.getArgument(0); u.setId(1L); return u;
        });
        when(teamRepository.save(any(Team.class))).thenAnswer(i -> {
            Team t = i.getArgument(0); t.setId(1L); return t;
        });
        when(teamStaffRepository.save(any(TeamStaff.class))).thenAnswer(i -> i.getArgument(0));
        TeamDivision mockDivision = TeamDivision.builder().id(1L).name("Elite").playerInviteCode("LION-ELITE-P-1234").build();
        when(membershipService.createDivision(eq(1L), eq("Elite"), isNull())).thenReturn(mockDivision);

        OnboardingResultDTO result = service.provisionTeam(dto);

        assertEquals("Lions", result.getTeamName());
        assertEquals("coach@test.com", result.getCoachEmail());
        assertNotNull(result.getCoachTempPassword());
        assertNotNull(result.getDivisionInviteCode());

        // Orchestrator publishes one TeamProvisioned event; fanout (email,
        // notification, audit) is handled by listeners.
        ArgumentCaptor<TeamProvisioned> captor = ArgumentCaptor.forClass(TeamProvisioned.class);
        verify(events).publishEvent(captor.capture());
        TeamProvisioned published = captor.getValue();
        assertThat(published.teamId()).isEqualTo(1L);
        assertThat(published.teamName()).isEqualTo("Lions");
        assertThat(published.coachEmail()).isEqualTo("coach@test.com");
        assertThat(published.coachUserId()).isEqualTo(1L);
        assertThat(published.isNewCoachUser()).isTrue();
        assertThat(published.divisionInviteCode()).isEqualTo("LION-ELITE-P-1234");

        // Orchestrator no longer talks to email / notification / audit directly.
        verifyNoInteractions(emailService, auditService);
    }

    @Test
    void provisionTeam_shouldReuseExistingUser() {
        TeamOnboardingDTO dto = TeamOnboardingDTO.builder()
                .teamName("Eagles").coachEmail("existing@test.com").build();

        when(teamRepository.existsByNameIgnoreCase("Eagles")).thenReturn(false);
        when(userRepository.existsByEmail("existing@test.com")).thenReturn(true);
        User existingUser = User.builder().id(5L).email("existing@test.com").role(UserRole.PLAYER).build();
        when(userRepository.findByEmail("existing@test.com")).thenReturn(Optional.of(existingUser));
        when(teamRepository.save(any(Team.class))).thenAnswer(i -> {
            Team t = i.getArgument(0); t.setId(2L); return t;
        });
        when(teamStaffRepository.save(any(TeamStaff.class))).thenAnswer(i -> i.getArgument(0));
        TeamDivision mockDivision = TeamDivision.builder().id(2L).name("Elite").playerInviteCode("EAGL-ELITE-P-5678").build();
        when(membershipService.createDivision(eq(2L), eq("Elite"), isNull())).thenReturn(mockDivision);

        OnboardingResultDTO result = service.provisionTeam(dto);

        assertNull(result.getCoachTempPassword()); // existing user gets no temp password
        assertEquals(UserRole.COACH, existingUser.getRole()); // upgraded

        ArgumentCaptor<TeamProvisioned> captor = ArgumentCaptor.forClass(TeamProvisioned.class);
        verify(events).publishEvent(captor.capture());
        assertThat(captor.getValue().isNewCoachUser()).isFalse();
        assertThat(captor.getValue().coachUserId()).isEqualTo(5L);
    }

    @Test
    void provisionTeam_shouldRejectDuplicateTeamName() {
        TeamOnboardingDTO dto = TeamOnboardingDTO.builder()
                .teamName("Existing Team").coachEmail("c@test.com").build();
        when(teamRepository.existsByNameIgnoreCase("Existing Team")).thenReturn(true);

        assertThrows(IllegalArgumentException.class, () -> service.provisionTeam(dto));
    }

    @Test
    void provisionTeam_shouldRequireTeamName() {
        TeamOnboardingDTO dto = TeamOnboardingDTO.builder().coachEmail("c@test.com").build();
        assertThrows(IllegalArgumentException.class, () -> service.provisionTeam(dto));
    }

    @Test
    void provisionTeam_shouldRequireCoachEmail() {
        TeamOnboardingDTO dto = TeamOnboardingDTO.builder().teamName("Lions").build();
        assertThrows(IllegalArgumentException.class, () -> service.provisionTeam(dto));
    }

    // ─── joinByTeamTag (deprecated — always throws) ───

    @Test
    void joinByTeamTag_shouldThrowUnsupportedOperation() {
        User user = User.builder().id(1L).email("new@test.com").role(UserRole.PLAYER).build();

        assertThrows(UnsupportedOperationException.class,
                () -> service.joinByTeamTag("DTX-ABC123", user));
    }

    // ─── changeStaffRole ───

    @Test
    void changeStaffRole_shouldOnlyAllowHeadCoach() {
        User requester = User.builder().id(1L).build();
        TeamStaff reqStaff = TeamStaff.builder().id(1L).role(TeamStaffRole.ASSISTANT_COACH).build();
        when(teamStaffRepository.findByUserIdAndTeamId(1L, 10L)).thenReturn(Optional.of(reqStaff));

        assertThrows(RuntimeException.class, () ->
                service.changeStaffRole(5L, TeamStaffRole.TEAM_MANAGER, requester, 10L));
    }

    // ─── rejectRequest ───

    @Test
    void rejectRequest_shouldUpdateStatus() {
        TeamOnboardingRequest request = TeamOnboardingRequest.builder().id(1L).teamName("Lions").status("APPLIED").build();
        when(onboardingRequestRepository.findById(1L)).thenReturn(Optional.of(request));

        service.rejectRequest(1L, "Not enough info");

        assertEquals("REJECTED", request.getStatus());
        assertEquals("Not enough info", request.getAdminNotes());
        verify(onboardingRequestRepository).save(request);
    }

    // ─── getTeamStaff ───

    @Test
    void getTeamStaff_shouldReturnMappedList() {
        User staffUser = User.builder().id(1L).email("staff@test.com").firstName("John").lastName("Doe").build();
        TeamStaff staff = TeamStaff.builder().id(1L).user(staffUser).role(TeamStaffRole.HEAD_COACH).build();
        when(teamStaffRepository.findByTeamId(10L)).thenReturn(List.of(staff));

        List<Map<String, Object>> result = service.getTeamStaff(10L);

        assertEquals(1, result.size());
        assertEquals("staff@test.com", result.get(0).get("email"));
        assertEquals("HEAD_COACH", result.get(0).get("role"));
    }
}
