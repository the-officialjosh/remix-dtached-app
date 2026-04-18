package com.dtached.notification.application.listener;

import com.dtached.team.domain.event.TeamProvisioned;
import com.dtached.notification.application.service.NotificationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class TeamNotificationListenerTest {

    @Mock private NotificationService notificationService;
    @InjectMocks private TeamNotificationListener listener;

    @Test
    void onTeamProvisionedCreatesInAppNotification() {
        TeamProvisioned event = TeamProvisioned.of(
                42L, "Lions", "DTX-ABCDEF", "Montreal",
                99L, "coach@test.com", "TempPass1", "LION-ELITE-P-1234");

        listener.on(event);

        verify(notificationService).send(
                eq(99L),
                eq("TEAM_PROVISIONED"),
                contains("Lions"),
                contains("DTX-ABCDEF"),
                isNull());
    }

    @Test
    void notificationFailureIsSwallowed() {
        TeamProvisioned event = TeamProvisioned.of(
                42L, "Lions", "DTX-ABCDEF", null,
                99L, "coach@test.com", null, "LION-ELITE-P-1234");
        doThrow(new RuntimeException("DB blip"))
                .when(notificationService).send(eq(99L), eq("TEAM_PROVISIONED"),
                        contains("Lions"), contains("DTX-ABCDEF"), isNull());

        assertThatCode(() -> listener.on(event)).doesNotThrowAnyException();
    }
}
