package com.dtached.coach.application.service;


import com.dtached.audit.application.service.AuditService;
import com.dtached.notification.port.NotificationPort;

import com.dtached.coach.api.request.SubmitCoachApplicationRequest;
import com.dtached.coach.api.response.CoachApplicationSummaryDTO;
import com.dtached.auth.domain.exception.UserNotFoundException;
import com.dtached.coach.infrastructure.mapper.CoachApplicationMapper;
import com.dtached.coach.domain.entity.CoachApplication;
import com.dtached.auth.domain.entity.User;
import com.dtached.shared.domain.enums.UserRole;
import com.dtached.team.application.provisioning.ProvisionedTeam;
import com.dtached.team.application.provisioning.TeamProvisioningCommand;
import com.dtached.team.application.provisioning.TeamProvisioningFacade;
import com.dtached.coach.infrastructure.repository.CoachApplicationRepository;
import com.dtached.auth.infrastructure.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import com.dtached.auth.application.service.UserService;

@ExtendWith(MockitoExtension.class)
class CoachApplicationServiceTest {

    @Mock private CoachApplicationRepository applicationRepo;
    @Mock private UserRepository userRepo;
    @Mock private UserService userService;
    @Mock private AuditService auditService;
    @Mock private TeamProvisioningFacade teamProvisioningFacade;
    @Mock private NotificationPort notificationPort;
    @Mock private CoachApplicationMapper coachApplicationMapper;
    @InjectMocks private CoachApplicationService service;

    private User buildUser(Long id, String email) {
        return User.builder().id(id).email(email).firstName("John").lastName("Doe").role(UserRole.PLAYER).build();
    }

    // ─── submit() ───

    @Test
    void submit_shouldCreateApplication() {
        User user = buildUser(1L, "coach@test.com");
        when(userService.findByEmail("coach@test.com")).thenReturn(user);
        when(applicationRepo.findByUserIdOrderByCreatedAtDesc(1L)).thenReturn(Optional.empty());
        when(applicationRepo.save(any())).thenAnswer(i -> i.getArgument(0));

        CoachApplication result = service.submit("coach@test.com",
                SubmitCoachApplicationRequest.builder()
                        .teamName("Tigers")
                        .city("Montreal")
                        .phone("514-555-1234")
                        .build());

        assertEquals("Tigers", result.getTeamName());
        assertEquals("APPLIED", result.getStatus());
        assertEquals("Montreal", result.getCity());
    }

    @Test
    void submit_shouldRejectDuplicate() {
        User user = buildUser(1L, "coach@test.com");
        when(userService.findByEmail("coach@test.com")).thenReturn(user);
        when(applicationRepo.findByUserIdOrderByCreatedAtDesc(1L))
                .thenReturn(Optional.of(CoachApplication.builder().status("APPLIED").build()));

        assertThrows(IllegalStateException.class,
                () -> service.submit("coach@test.com", SubmitCoachApplicationRequest.builder().build()));
    }

    @Test
    void submit_shouldAllowReapplyAfterRejection() {
        User user = buildUser(1L, "coach@test.com");
        when(userService.findByEmail("coach@test.com")).thenReturn(user);
        when(applicationRepo.findByUserIdOrderByCreatedAtDesc(1L))
                .thenReturn(Optional.of(CoachApplication.builder().status("REJECTED").build()));
        when(applicationRepo.save(any())).thenAnswer(i -> i.getArgument(0));

        CoachApplication result = service.submit("coach@test.com", SubmitCoachApplicationRequest.builder().build());

        assertEquals("APPLIED", result.getStatus());
    }

    @Test
    void submit_shouldThrowForUnknownUser() {
        when(userService.findByEmail("nobody@test.com"))
                .thenThrow(new UserNotFoundException("User not found: nobody@test.com"));

        assertThrows(UserNotFoundException.class,
                () -> service.submit("nobody@test.com", SubmitCoachApplicationRequest.builder().build()));
    }

    // ─── submitPublic() ───

    @Test
    void submitPublic_shouldCreateWithoutUser() {
        when(applicationRepo.save(any())).thenAnswer(i -> i.getArgument(0));

        CoachApplication result = service.submitPublic(
                SubmitCoachApplicationRequest.builder()
                        .fullName("Jane Smith")
                        .email("jane@external.com")
                        .teamName("Hawks")
                        .build());

        assertNull(result.getUser());
        assertEquals("Jane Smith", result.getFullName());
        assertEquals("APPLIED", result.getStatus());
    }

    // ─── getMyApplication() ───

    @Test
    void getMyApplication_shouldReturnExisting() {
        User user = buildUser(1L, "coach@test.com");
        CoachApplication app = CoachApplication.builder()
                .id(5L).status("APPLIED").teamName("Lions")
                .createdAt(LocalDateTime.of(2026, 3, 1, 12, 0)).build();
        CoachApplicationSummaryDTO dto = CoachApplicationSummaryDTO.builder()
                .id(5L).status("APPLIED").teamName("Lions")
                .createdAt("2026-03-01T12:00").build();
        when(userService.findByEmail("coach@test.com")).thenReturn(user);
        when(applicationRepo.findByUserIdOrderByCreatedAtDesc(1L)).thenReturn(Optional.of(app));
        when(coachApplicationMapper.toSummaryDTO(app)).thenReturn(dto);

        Object result = service.getMyApplication("coach@test.com");

        assertInstanceOf(CoachApplicationSummaryDTO.class, result);
        CoachApplicationSummaryDTO summaryResult = (CoachApplicationSummaryDTO) result;
        assertEquals("APPLIED", summaryResult.getStatus());
        assertEquals("Lions", summaryResult.getTeamName());
    }

    @Test
    void getMyApplication_shouldReturnNoneWhenNotApplied() {
        User user = buildUser(1L, "new@test.com");
        when(userService.findByEmail("new@test.com")).thenReturn(user);
        when(applicationRepo.findByUserIdOrderByCreatedAtDesc(1L)).thenReturn(Optional.empty());

        Object result = service.getMyApplication("new@test.com");

        assertInstanceOf(CoachApplicationSummaryDTO.class, result);
        assertEquals("NONE", ((CoachApplicationSummaryDTO) result).getStatus());
    }

    // ─── approve() ───

    @Test
    void approve_shouldUpgradeUserToCoach() {
        User user = buildUser(1L, "coach@test.com");
        CoachApplication app = CoachApplication.builder()
                .id(5L).user(user).status("APPLIED").build();
        when(applicationRepo.findById(5L)).thenReturn(Optional.of(app));

        service.approve(5L);

        assertEquals("APPROVED", app.getStatus());
        assertEquals(UserRole.COACH, user.getRole());
        verify(userRepo).save(user);
        assertNotNull(app.getReviewedAt());
    }

    @Test
    void approve_shouldHandleNullUser() {
        CoachApplication app = CoachApplication.builder()
                .id(5L).user(null).status("APPLIED").build();
        when(applicationRepo.findById(5L)).thenReturn(Optional.of(app));

        service.approve(5L);

        assertEquals("APPROVED", app.getStatus());
        verify(userRepo, never()).save(any());
    }

    // ─── reject() ───

    @Test
    void reject_shouldSetStatusAndNotes() {
        CoachApplication app = CoachApplication.builder()
                .id(5L).status("APPLIED").build();
        when(applicationRepo.findById(5L)).thenReturn(Optional.of(app));
        when(applicationRepo.save(any())).thenAnswer(i -> i.getArgument(0));

        CoachApplication result = service.reject(5L, "Not enough experience");

        assertEquals("REJECTED", result.getStatus());
        assertEquals("Not enough experience", result.getAdminNotes());
        assertNotNull(result.getReviewedAt());
    }

    // ─── getAllApplications() ───

    @Test
    void getAllApplications_shouldReturnAll() {
        when(applicationRepo.findAllByOrderByCreatedAtDesc())
                .thenReturn(List.of(CoachApplication.builder().build()));

        assertEquals(1, service.getAllApplications().size());
    }

    // ─── approveAndProvision() ───

    @Test
    void approveAndProvision_shouldDelegateToFacade_whenTeamInfoPresent() {
        User user = buildUser(1L, "coach@test.com");
        CoachApplication app = CoachApplication.builder()
                .id(5L).user(user).status("APPLIED")
                .fullName("Alice Smith").email("coach@test.com")
                .teamName("Lions").city("Montreal").build();
        when(applicationRepo.findById(5L)).thenReturn(Optional.of(app));
        when(teamProvisioningFacade.provision(any(TeamProvisioningCommand.class)))
                .thenReturn(new ProvisionedTeam(
                        100L, "Lions", "DTX-ABC123",
                        1L, 200L, "LION-P-0001",
                        "coach@test.com", "tempPw123", true));

        Map<String, Object> result = service.approveAndProvision(5L);

        assertEquals("Approved & team provisioned", result.get("message"));
        assertEquals(100L, result.get("teamId"));
        assertEquals("Lions", result.get("teamName"));
        assertEquals("DTX-ABC123", result.get("teamTag"));
        assertEquals("LION-P-0001", result.get("divisionInviteCode"));

        ArgumentCaptor<TeamProvisioningCommand> captor =
                ArgumentCaptor.forClass(TeamProvisioningCommand.class);
        verify(teamProvisioningFacade).provision(captor.capture());
        TeamProvisioningCommand cmd = captor.getValue();
        assertThat(cmd.team().name()).isEqualTo("Lions");
        assertThat(cmd.team().city()).isEqualTo("Montreal");
        assertThat(cmd.coach().email()).isEqualTo("coach@test.com");
        assertThat(cmd.coach().firstName()).isEqualTo("Alice");
        assertThat(cmd.coach().lastName()).isEqualTo("Smith");
        assertThat(cmd.context().source()).isEqualTo(
                com.dtached.team.application.provisioning.ProvisioningContext.Source.COACH_APPLICATION_APPROVAL);
        assertThat(cmd.context().idempotencyKey()).isEqualTo("coach-app-5");
        assertThat(cmd.context().adminUserId()).isEqualTo(1L);
    }

    @Test
    void approveAndProvision_shouldSkipProvisioningWhenNoTeamName() {
        User user = buildUser(1L, "coach@test.com");
        CoachApplication app = CoachApplication.builder()
                .id(5L).user(user).status("APPLIED").teamName(null).build();
        when(applicationRepo.findById(5L)).thenReturn(Optional.of(app));

        Map<String, Object> result = service.approveAndProvision(5L);

        assertEquals("Approved (no team to provision)", result.get("message"));
        verifyNoInteractions(teamProvisioningFacade);
    }

    @Test
    void approveAndProvision_shouldTolerateProvisioningFailure() {
        User user = buildUser(1L, "coach@test.com");
        CoachApplication app = CoachApplication.builder()
                .id(5L).user(user).status("APPLIED")
                .fullName("Alice Smith").email("coach@test.com")
                .teamName("Lions").build();
        when(applicationRepo.findById(5L)).thenReturn(Optional.of(app));
        when(teamProvisioningFacade.provision(any(TeamProvisioningCommand.class)))
                .thenThrow(new IllegalArgumentException("duplicate team name"));

        Map<String, Object> result = service.approveAndProvision(5L);

        assertThat((String) result.get("message")).contains("Approved but team provisioning failed");
        assertEquals(5L, result.get("applicationId"));
    }
}
