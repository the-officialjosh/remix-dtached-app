package com.dtached.team.domain.entity;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import com.dtached.team.domain.entity.TeamInvite;

/**
 * Pure Java unit tests for {@link TeamInvite#revoke()}.
 *
 * <p>No Spring context, no Mockito. Invites are built via the Lombok builder and
 * assertions are made directly on field values.
 *
 * @see com.dtached.team.application.service.DirectInviteService#revokeInvite — calls revoke()
 */
class TeamInviteRevokeTest {

    @Test
    @DisplayName("revoke() sets status to REVOKED from PENDING_ACCEPTANCE")
    void revoke_setsStatusRevoked() {
        TeamInvite invite = TeamInvite.builder()
                .id(1L)
                .inviteCode("DIR-ABCD1234")
                .status("PENDING_ACCEPTANCE")
                .build();

        invite.revoke();

        assertThat(invite.getStatus()).isEqualTo("REVOKED");
    }

    @ParameterizedTest
    @ValueSource(strings = {"REVOKED", "ACCEPTED", "DECLINED", "EXHAUSTED"})
    @DisplayName("revoke() throws when invite is already in a terminal status")
    void revoke_throwsOnTerminalStatus(String terminalStatus) {
        TeamInvite invite = TeamInvite.builder()
                .id(1L)
                .inviteCode("DIR-ABCD1234")
                .status(terminalStatus)
                .build();

        assertThatThrownBy(invite::revoke)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(terminalStatus);
    }

    @Test
    @DisplayName("revoke() does not mutate status when it throws (no partial mutation)")
    void revoke_noPartialMutationOnThrow() {
        TeamInvite invite = TeamInvite.builder()
                .id(1L)
                .inviteCode("DIR-ABCD1234")
                .status("ACCEPTED")
                .build();

        assertThatThrownBy(invite::revoke)
                .isInstanceOf(IllegalStateException.class);

        // Status is unchanged — the throw happened before any mutation
        assertThat(invite.getStatus()).isEqualTo("ACCEPTED");
    }
}
