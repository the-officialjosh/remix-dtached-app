package com.dtached.team.application.provisioning;

import com.dtached.team.api.response.TeamOnboardingDTO;
import com.dtached.coach.domain.entity.CoachApplication;
import com.dtached.team.domain.entity.TeamOnboardingRequest;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import com.dtached.team.application.provisioning.TeamDetails;
import com.dtached.team.domain.entity.Team;

class TeamDetailsTest {

    @Test
    void canonicalCtor_rejectsNullName() {
        assertThatThrownBy(() -> new TeamDetails(null, null, null, null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void canonicalCtor_rejectsBlankName() {
        assertThatThrownBy(() -> new TeamDetails("   ", null, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Team name is required");
    }

    @Test
    void fromAdminDto_trimsAndCopies() {
        TeamOnboardingDTO dto = TeamOnboardingDTO.builder()
                .teamName("  Lions  ")
                .city("  Montreal  ")
                .provinceState(" QC ")
                .coachEmail("coach@example.com")
                .build();

        TeamDetails details = TeamDetails.fromAdminDto(dto);

        assertThat(details.name()).isEqualTo("Lions");
        assertThat(details.city()).isEqualTo("Montreal");
        assertThat(details.provinceState()).isEqualTo("QC");
        assertThat(details.type()).isEqualTo("7v7");
    }

    @Test
    void fromAdminDto_treatsBlankOptionalFieldsAsNull() {
        TeamOnboardingDTO dto = TeamOnboardingDTO.builder()
                .teamName("Lions")
                .city("   ")
                .provinceState("")
                .coachEmail("coach@example.com")
                .build();

        TeamDetails details = TeamDetails.fromAdminDto(dto);

        assertThat(details.city()).isNull();
        assertThat(details.provinceState()).isNull();
    }

    @Test
    void fromAdminDto_requiresName() {
        TeamOnboardingDTO dto = TeamOnboardingDTO.builder()
                .teamName(" ")
                .coachEmail("coach@example.com")
                .build();

        assertThatThrownBy(() -> TeamDetails.fromAdminDto(dto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("team name");
    }

    @Test
    void fromApplication_usesTeamName() {
        CoachApplication app = CoachApplication.builder()
                .teamName(" Hawks ")
                .city(" Toronto ")
                .email("c@test.com")
                .build();

        TeamDetails details = TeamDetails.fromApplication(app);

        assertThat(details.name()).isEqualTo("Hawks");
        assertThat(details.city()).isEqualTo("Toronto");
        assertThat(details.provinceState()).isNull();
        assertThat(details.type()).isEqualTo("7v7");
    }

    @Test
    void fromOnboardingRequest_usesProvinceState() {
        TeamOnboardingRequest req = TeamOnboardingRequest.builder()
                .teamName("Eagles")
                .city("Laval")
                .provinceState("QC")
                .coachEmail("c@test.com")
                .build();

        TeamDetails details = TeamDetails.fromOnboardingRequest(req);

        assertThat(details.name()).isEqualTo("Eagles");
        assertThat(details.city()).isEqualTo("Laval");
        assertThat(details.provinceState()).isEqualTo("QC");
    }

    // ─── compact-constructor trimming (issue #219) ───

    @Test
    void canonicalCtor_trimsLeadingSpaces() {
        TeamDetails details = new TeamDetails(" Team A", null, null, "7v7");
        assertThat(details.name()).isEqualTo("Team A");
    }

    @Test
    void canonicalCtor_trimsTrailingSpaces() {
        TeamDetails details = new TeamDetails("Team A ", null, null, "7v7");
        assertThat(details.name()).isEqualTo("Team A");
    }

    @Test
    void canonicalCtor_trimsSurroundingSpaces() {
        TeamDetails details = new TeamDetails("  Team A  ", null, null, "7v7");
        assertThat(details.name()).isEqualTo("Team A");
    }
}
