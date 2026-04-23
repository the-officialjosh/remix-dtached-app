package com.dtached.uniform.infrastructure.email;

import com.dtached.notification.port.EmailPort;
import com.dtached.uniform.application.service.UniformRequestService;
import com.dtached.uniform.domain.entity.UniformRequest;
import com.dtached.uniform.domain.event.UniformRequestSubmitted;
import com.dtached.team.domain.entity.Team;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UniformEmailListenerTest {

    @Mock private EmailPort emailPort;
    @Mock private UniformRequestService uniformService;
    @InjectMocks private UniformEmailListener listener;

    @Test
    void onSubmitted_sendsEmailToAdminRecipient() {
        ReflectionTestUtils.setField(listener, "adminRecipient", "info@dtachedsports.com");
        Team team = Team.builder().name("Bandits").build();
        team.setId(1L);
        UniformRequest req = UniformRequest.builder().team(team).build();
        req.setId(42L);
        when(uniformService.getById(42L)).thenReturn(req);

        listener.onSubmitted(UniformRequestSubmitted.of(42L, 1L, 10L));

        ArgumentCaptor<String> to = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> recipient = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> subject = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(emailPort).sendCustomAdminEmail(to.capture(), recipient.capture(), subject.capture(), body.capture());
        assertThat(to.getValue()).isEqualTo("info@dtachedsports.com");
        assertThat(subject.getValue()).contains("uniform").contains("Bandits");
        assertThat(body.getValue()).contains("42");
    }
}
