package com.dtached.team.application.service;

import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamOnboardingRequest;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.auth.domain.entity.User;
import com.dtached.team.infrastructure.repository.TeamOnboardingRequestRepository;
import com.dtached.team.infrastructure.repository.TeamRepository;
import com.dtached.team.infrastructure.repository.TeamStaffRepository;
import com.dtached.shared.domain.enums.TeamStaffRole;
import com.dtached.shared.domain.enums.UserRole;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import com.dtached.auth.domain.entity.User;
import com.dtached.team.application.service.TeamOnboardingService;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamOnboardingRequest;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.team.infrastructure.repository.TeamOnboardingRequestRepository;
import com.dtached.team.infrastructure.repository.TeamRepository;
import com.dtached.team.infrastructure.repository.TeamStaffRepository;
import com.dtached.audit.application.service.AuditService;
import com.dtached.notification.application.service.EmailService;

/**
 * After RFC B2 (#329) the core {@code provisionTeam} path moved to
 * {@link com.dtached.team.application.provisioning.TeamProvisioningFacade}; this service retains
 * only the legacy / narrow helpers (staff management, onboarding-request
 * lifecycle, resend-email). Those are what this test exercises.
 */
@ExtendWith(MockitoExtension.class)
class TeamOnboardingServiceTest {

    @Mock private TeamRepository teamRepository;
    @Mock private TeamStaffRepository teamStaffRepository;
    @Mock private TeamOnboardingRequestRepository onboardingRequestRepository;
    @Mock private EmailService emailService;
    @Mock private AuditService auditService;
    @InjectMocks private TeamOnboardingService service;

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

    // ─── resendProvisioningEmail ───

    @Test
    void resendProvisioningEmail_shouldSendEmailAndAudit() {
        Team team = Team.builder().id(10L).name("Lions").teamTag("DTX-ABCDEF").build();
        User coach = User.builder().id(1L).email("coach@test.com").build();
        TeamStaff headCoach = TeamStaff.builder().id(1L).user(coach).role(TeamStaffRole.HEAD_COACH).team(team).build();
        when(teamRepository.findById(10L)).thenReturn(Optional.of(team));
        when(teamStaffRepository.findByTeamId(10L)).thenReturn(List.of(headCoach));

        service.resendProvisioningEmail(10L);

        verify(emailService).sendTeamAddedToExistingCoach("coach@test.com", "Lions", "DTX-ABCDEF");
        verify(auditService).logAction(eq("TEAMS"), eq(10L), eq("RESEND_EMAIL"), any(), any(), anyString());
    }

    @Test
    void resendProvisioningEmail_shouldThrowWhenNoTeam() {
        when(teamRepository.findById(10L)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class, () -> service.resendProvisioningEmail(10L));
    }

    @Test
    void resendProvisioningEmail_shouldThrowWhenNoHeadCoach() {
        Team team = Team.builder().id(10L).name("Lions").teamTag("DTX-ABCDEF").build();
        User coach = User.builder().id(1L).email("assistant@test.com").build();
        TeamStaff assistant = TeamStaff.builder().id(1L).user(coach).role(TeamStaffRole.ASSISTANT_COACH).team(team).build();
        when(teamRepository.findById(10L)).thenReturn(Optional.of(team));
        when(teamStaffRepository.findByTeamId(10L)).thenReturn(List.of(assistant));

        assertThrows(IllegalArgumentException.class, () -> service.resendProvisioningEmail(10L));
    }
}
