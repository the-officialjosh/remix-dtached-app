package com.dtached.team.application.provisioning;

import com.dtached.team.api.response.OnboardingResultDTO;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import com.dtached.team.application.provisioning.ProvisionedTeam;

class ProvisionedTeamTest {

    @Test
    void rejectsNullRequiredFields() {
        assertThatThrownBy(() -> new ProvisionedTeam(
                null, "Lions", "DTX-ABC", 1L, 2L, "CODE", "c@x.com", null, false))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("teamId");
    }

    @Test
    void invariant_newUserMustHaveTempPassword() {
        assertThatThrownBy(() -> new ProvisionedTeam(
                1L, "Lions", "DTX-ABC", 1L, 2L, "CODE", "c@x.com", null, true))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("coachTempPassword");
    }

    @Test
    void invariant_existingUserAllowsNullTempPassword() {
        ProvisionedTeam result = new ProvisionedTeam(
                1L, "Lions", "DTX-ABC", 5L, 2L, "CODE", "c@x.com", null, false);

        assertThat(result.coachTempPassword()).isNull();
        assertThat(result.newCoachUserCreated()).isFalse();
    }

    @Test
    void toLegacyResult_preservesAllVisibleFields() {
        ProvisionedTeam result = new ProvisionedTeam(
                1L, "Lions", "DTX-ABCDEF",
                2L, 3L, "LION-ELITE-P-1234",
                "coach@test.com", "tempPw123", true);

        OnboardingResultDTO dto = result.toLegacyResult();

        assertThat(dto.getTeamId()).isEqualTo(1L);
        assertThat(dto.getTeamName()).isEqualTo("Lions");
        assertThat(dto.getTeamTag()).isEqualTo("DTX-ABCDEF");
        assertThat(dto.getDivisionInviteCode()).isEqualTo("LION-ELITE-P-1234");
        assertThat(dto.getCoachEmail()).isEqualTo("coach@test.com");
        assertThat(dto.getCoachTempPassword()).isEqualTo("tempPw123");
    }

    @Test
    void toLegacyResult_passesThroughNullTempPassword() {
        ProvisionedTeam result = new ProvisionedTeam(
                1L, "Lions", "DTX-ABCDEF",
                2L, 3L, "LION-ELITE-P-1234",
                "coach@test.com", null, false);

        OnboardingResultDTO dto = result.toLegacyResult();

        assertThat(dto.getCoachTempPassword()).isNull();
    }
}
