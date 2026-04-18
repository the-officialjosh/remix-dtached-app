package com.dtached.team.application.provisioning;

import com.dtached.team.api.response.TeamOnboardingDTO;
import com.dtached.coach.domain.entity.CoachApplication;
import com.dtached.team.domain.entity.TeamOnboardingRequest;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import com.dtached.team.application.provisioning.CoachDetails;

class CoachDetailsTest {

    @Test
    void canonicalCtor_lowercasesAndTrimsEmail() {
        CoachDetails coach = new CoachDetails("  COACH@Example.COM  ", "Alice", "Smith");

        assertThat(coach.email()).isEqualTo("coach@example.com");
        assertThat(coach.firstName()).isEqualTo("Alice");
        assertThat(coach.lastName()).isEqualTo("Smith");
    }

    @Test
    void canonicalCtor_rejectsBlankEmail() {
        assertThatThrownBy(() -> new CoachDetails("   ", null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("email is required");
    }

    @Test
    void canonicalCtor_rejectsNullEmail() {
        assertThatThrownBy(() -> new CoachDetails(null, null, null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void firstNameOrDefault_fallsBackToDefault_whenNull() {
        CoachDetails coach = new CoachDetails("a@b.com", null, null);

        assertThat(coach.firstNameOrDefault()).isEqualTo(CoachDetails.DEFAULT_FIRST_NAME);
    }

    @Test
    void firstNameOrDefault_fallsBackToDefault_whenBlank() {
        CoachDetails coach = new CoachDetails("a@b.com", "   ", null);

        assertThat(coach.firstNameOrDefault()).isEqualTo(CoachDetails.DEFAULT_FIRST_NAME);
    }

    @Test
    void lastNameOrEmpty_returnsEmpty_whenNull() {
        CoachDetails coach = new CoachDetails("a@b.com", "A", null);

        assertThat(coach.lastNameOrEmpty()).isEmpty();
    }

    @Test
    void fromAdminDto_splitsFullNameOnFirstWhitespace() {
        TeamOnboardingDTO dto = TeamOnboardingDTO.builder()
                .teamName("Lions")
                .coachEmail("coach@test.com")
                .coachName("  Alice  Mary  Smith  ")
                .build();

        CoachDetails coach = CoachDetails.fromAdminDto(dto);

        assertThat(coach.firstName()).isEqualTo("Alice");
        // "Mary Smith" survives (split only breaks at the first whitespace run)
        assertThat(coach.lastName()).isEqualTo("Mary  Smith");
    }

    @Test
    void fromAdminDto_handlesMissingName() {
        TeamOnboardingDTO dto = TeamOnboardingDTO.builder()
                .teamName("Lions")
                .coachEmail("coach@test.com")
                .build();

        CoachDetails coach = CoachDetails.fromAdminDto(dto);

        assertThat(coach.firstName()).isNull();
        assertThat(coach.lastName()).isNull();
        assertThat(coach.firstNameOrDefault()).isEqualTo(CoachDetails.DEFAULT_FIRST_NAME);
    }

    @Test
    void fromApplication_takesFullNameAndEmail() {
        CoachApplication app = CoachApplication.builder()
                .email(" coach@Example.com ")
                .fullName("Bob Jones")
                .build();

        CoachDetails coach = CoachDetails.fromApplication(app);

        assertThat(coach.email()).isEqualTo("coach@example.com");
        assertThat(coach.firstName()).isEqualTo("Bob");
        assertThat(coach.lastName()).isEqualTo("Jones");
    }

    @Test
    void fromOnboardingRequest_usesSeparateNameFields() {
        TeamOnboardingRequest req = TeamOnboardingRequest.builder()
                .coachEmail(" COACH@test.COM ")
                .coachFirstName(" Carol ")
                .coachLastName(" Davis ")
                .build();

        CoachDetails coach = CoachDetails.fromOnboardingRequest(req);

        assertThat(coach.email()).isEqualTo("coach@test.com");
        assertThat(coach.firstName()).isEqualTo("Carol");
        assertThat(coach.lastName()).isEqualTo("Davis");
    }

    @Test
    void fromOnboardingRequest_normalizesBlankFirstLastNames() {
        TeamOnboardingRequest req = TeamOnboardingRequest.builder()
                .coachEmail("c@test.com")
                .coachFirstName("  ")
                .coachLastName("")
                .build();

        CoachDetails coach = CoachDetails.fromOnboardingRequest(req);

        assertThat(coach.firstName()).isNull();
        assertThat(coach.lastName()).isNull();
    }
}
