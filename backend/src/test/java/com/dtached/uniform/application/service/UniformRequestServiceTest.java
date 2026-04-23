package com.dtached.uniform.application.service;

import com.dtached.auth.domain.entity.User;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.audit.application.service.AuditService;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.infrastructure.repository.TeamRepository;
import com.dtached.uniform.domain.entity.UniformRequest;
import com.dtached.uniform.domain.entity.UniformRequestStatusEvent;
import com.dtached.uniform.domain.enums.UniformRequestStatus;
import com.dtached.uniform.domain.event.UniformRequestSubmitted;
import com.dtached.uniform.infrastructure.repository.UniformRequestRepository;
import com.dtached.uniform.infrastructure.repository.UniformRequestStatusEventRepository;
import com.dtached.uniform.infrastructure.repository.UniformTemplateRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UniformRequestServiceTest {

    @Mock private UniformRequestRepository requestRepo;
    @Mock private UniformRequestStatusEventRepository eventRepo;
    @Mock private TeamRepository teamRepo;
    @Mock private UserRepository userRepo;
    @Mock private UniformStatusMachine statusMachine;
    @Mock private UniformRosterSnapshotService snapshotService;
    @Mock private ApplicationEventPublisher publisher;
    @Mock private AuditService auditService;
    @Mock private UniformTemplateRepository templateRepo;

    @InjectMocks private UniformRequestService service;

    private Team team;
    private User coach;

    @BeforeEach
    void seed() {
        team = Team.builder().name("Bandits").build();
        team.setId(1L);
        coach = User.builder().id(10L).build();
    }

    @Test
    void getOrCreateDraft_returnsExistingDraft() {
        UniformRequest existing = UniformRequest.builder()
                .team(team).status(UniformRequestStatus.DRAFT).build();
        existing.setId(99L);
        when(requestRepo.findCurrentDraftForTeam(1L)).thenReturn(Optional.of(existing));

        UniformRequest result = service.getOrCreateDraft(1L);

        assertThat(result.getId()).isEqualTo(99L);
        verify(requestRepo, never()).save(any());
    }

    @Test
    void getOrCreateDraft_createsNewDraftWhenNone() {
        when(requestRepo.findCurrentDraftForTeam(1L)).thenReturn(Optional.empty());
        when(teamRepo.findById(1L)).thenReturn(Optional.of(team));
        when(requestRepo.save(any())).thenAnswer(inv -> {
            UniformRequest r = inv.getArgument(0);
            r.setId(42L);
            return r;
        });

        UniformRequest result = service.getOrCreateDraft(1L);

        assertThat(result.getStatus()).isEqualTo(UniformRequestStatus.DRAFT);
        assertThat(result.getTeam()).isSameAs(team);
    }

    @Test
    void submit_transitionsFromDraftToPending_writesStatusEvent_publishesDomainEvent() {
        UniformRequest draft = UniformRequest.builder()
                .team(team).status(UniformRequestStatus.DRAFT).build();
        draft.setId(42L);
        when(requestRepo.findById(42L)).thenReturn(Optional.of(draft));
        when(userRepo.findById(10L)).thenReturn(Optional.of(coach));
        when(snapshotService.buildFromTeam(draft, team)).thenReturn(java.util.List.of());
        when(requestRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        UniformRequest result = service.submit(42L, 10L);

        verify(statusMachine).assertTransition(UniformRequestStatus.DRAFT, UniformRequestStatus.PENDING);
        assertThat(result.getStatus()).isEqualTo(UniformRequestStatus.PENDING);
        assertThat(result.getSubmittedAt()).isNotNull();
        assertThat(result.getSubmittedBy()).isSameAs(coach);

        ArgumentCaptor<UniformRequestStatusEvent> evCap = ArgumentCaptor.forClass(UniformRequestStatusEvent.class);
        verify(eventRepo).save(evCap.capture());
        assertThat(evCap.getValue().getFromStatus()).isEqualTo(UniformRequestStatus.DRAFT);
        assertThat(evCap.getValue().getToStatus()).isEqualTo(UniformRequestStatus.PENDING);

        ArgumentCaptor<UniformRequestSubmitted> domainCap = ArgumentCaptor.forClass(UniformRequestSubmitted.class);
        verify(publisher).publishEvent(domainCap.capture());
        assertThat(domainCap.getValue().uniformRequestId()).isEqualTo(42L);
    }

    @Test
    void submit_fromNonDraft_throws() {
        UniformRequest pending = UniformRequest.builder()
                .team(team).status(UniformRequestStatus.PENDING).build();
        pending.setId(42L);
        when(requestRepo.findById(42L)).thenReturn(Optional.of(pending));
        doThrow(new IllegalStateException("bad"))
                .when(statusMachine).assertTransition(UniformRequestStatus.PENDING, UniformRequestStatus.PENDING);

        assertThatThrownBy(() -> service.submit(42L, 10L))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void audit_failure_does_not_roll_back_submit() {
        UniformRequest draft = UniformRequest.builder()
                .team(team).status(UniformRequestStatus.DRAFT).build();
        draft.setId(42L);
        when(requestRepo.findById(42L)).thenReturn(Optional.of(draft));
        when(userRepo.findById(10L)).thenReturn(Optional.of(coach));
        when(snapshotService.buildFromTeam(draft, team)).thenReturn(java.util.List.of());
        when(requestRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        doThrow(new RuntimeException("audit down")).when(eventRepo).save(any());

        UniformRequest result = service.submit(42L, 10L);
        assertThat(result.getStatus()).isEqualTo(UniformRequestStatus.PENDING);
    }
}
