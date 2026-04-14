package com.dtached.events.listener;

import com.dtached.events.TeamProvisioned;
import com.dtached.service.EmailService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class TeamEmailListenerTest {

    @Mock private EmailService emailService;
    @InjectMocks private TeamEmailListener listener;

    @Test
    void onTeamProvisionedSendsWelcomeEmail() {
        TeamProvisioned event = TeamProvisioned.of(
                42L, "Lions", "DTX-ABCDEF", "Montreal",
                99L, "coach@test.com", "TempPass1", "LION-ELITE-P-1234");

        listener.on(event);

        verify(emailService).sendTeamProvisioningEmail(
                "coach@test.com", "Lions", "DTX-ABCDEF", "TempPass1");
    }

    @Test
    void onTeamProvisionedWithExistingUserOmitsTempPassword() {
        TeamProvisioned event = TeamProvisioned.of(
                42L, "Lions", "DTX-ABCDEF", null,
                99L, "coach@test.com", null, "LION-ELITE-P-1234");

        listener.on(event);

        verify(emailService).sendTeamProvisioningEmail(
                "coach@test.com", "Lions", "DTX-ABCDEF", null);
    }

    @Test
    void emailFailureIsSwallowedSoItCannotRollBackTheTransaction() {
        TeamProvisioned event = TeamProvisioned.of(
                42L, "Lions", "DTX-ABCDEF", "Montreal",
                99L, "coach@test.com", "TempPass1", "LION-ELITE-P-1234");
        doThrow(new RuntimeException("Postmark unreachable"))
                .when(emailService).sendTeamProvisioningEmail(
                        "coach@test.com", "Lions", "DTX-ABCDEF", "TempPass1");

        assertThatCode(() -> listener.on(event)).doesNotThrowAnyException();
    }
}
