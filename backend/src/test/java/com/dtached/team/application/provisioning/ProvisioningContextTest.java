package com.dtached.team.application.provisioning;

import com.dtached.coach.domain.entity.CoachApplication;
import com.dtached.auth.domain.entity.User;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import com.dtached.team.application.provisioning.ProvisioningContext;

class ProvisioningContextTest {

    @Test
    void canonicalCtor_generatesCorrelationIdWhenMissing() {
        ProvisioningContext ctx = new ProvisioningContext(
                ProvisioningContext.Source.ADMIN_DIRECT, null, null, null);

        assertThat(ctx.correlationId()).isNotNull();
    }

    @Test
    void canonicalCtor_preservesExplicitCorrelationId() {
        UUID explicit = UUID.randomUUID();
        ProvisioningContext ctx = new ProvisioningContext(
                ProvisioningContext.Source.ADMIN_DIRECT, null, null, explicit);

        assertThat(ctx.correlationId()).isEqualTo(explicit);
    }

    @Test
    void canonicalCtor_rejectsNullSource() {
        assertThatThrownBy(() -> new ProvisioningContext(null, null, null, null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("source");
    }

    @Test
    void adminDirect_capturesAdminIdAndKey() {
        User admin = User.builder().id(42L).email("admin@test.com").build();

        ProvisioningContext ctx = ProvisioningContext.adminDirect(admin, "idem-001");

        assertThat(ctx.source()).isEqualTo(ProvisioningContext.Source.ADMIN_DIRECT);
        assertThat(ctx.adminUserId()).isEqualTo(42L);
        assertThat(ctx.idempotencyKey()).isEqualTo("idem-001");
        assertThat(ctx.correlationId()).isNotNull();
    }

    @Test
    void adminDirect_tolerateNullAdmin() {
        ProvisioningContext ctx = ProvisioningContext.adminDirect(null, null);

        assertThat(ctx.adminUserId()).isNull();
        assertThat(ctx.idempotencyKey()).isNull();
        assertThat(ctx.correlationId()).isNotNull();
    }

    @Test
    void fromApplication_derivesIdempotencyKey() {
        User admin = User.builder().id(1L).email("admin@test.com").build();
        CoachApplication app = CoachApplication.builder().id(99L).build();

        ProvisioningContext ctx = ProvisioningContext.fromApplication(app, admin);

        assertThat(ctx.source()).isEqualTo(ProvisioningContext.Source.COACH_APPLICATION_APPROVAL);
        assertThat(ctx.adminUserId()).isEqualTo(1L);
        assertThat(ctx.idempotencyKey()).isEqualTo("coach-app-99");
    }

    @Test
    void fromOnboardingRequest_derivesIdempotencyKey() {
        ProvisioningContext ctx = ProvisioningContext.fromOnboardingRequest(77L, null);

        assertThat(ctx.source()).isEqualTo(ProvisioningContext.Source.ONBOARDING_REQUEST_APPROVAL);
        assertThat(ctx.adminUserId()).isNull();
        assertThat(ctx.idempotencyKey()).isEqualTo("onboarding-req-77");
    }
}
