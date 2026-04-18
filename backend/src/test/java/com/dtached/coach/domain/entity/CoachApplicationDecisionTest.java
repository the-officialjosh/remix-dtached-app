package com.dtached.coach.domain.entity;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Pure Java unit tests for {@link CoachApplication#approve()} and
 * {@link CoachApplication#reject(String)}.
 *
 * <p>Verifies that each behavior method encapsulates its status transition
 * plus the review timestamp, and guards against redundant transitions so the
 * {@code reviewedAt} stamp (used for audit) isn't silently overwritten by an
 * accidental double-apply.
 *
 * <p>Role-upgrade, notification, and audit side effects remain in
 * {@link com.dtached.coach.application.service.CoachApplicationService}; these tests focus on
 * the entity's own state only.
 */
class CoachApplicationDecisionTest {

    // ─── approve() ───

    @Test
    @DisplayName("approve() flips status to APPROVED and stamps reviewedAt")
    void approve_setsStatusAndReviewedAt() {
        CoachApplication app = CoachApplication.builder()
                .id(1L).fullName("Alice").email("a@x.com")
                .status("APPLIED")
                .build();
        assertThat(app.getReviewedAt()).isNull();

        app.approve();

        assertThat(app.getStatus()).isEqualTo("APPROVED");
        assertThat(app.getReviewedAt()).isNotNull();
    }

    @Test
    @DisplayName("approve() refreshes reviewedAt when reapproving from a non-APPROVED state")
    void approve_fromRejectedMovesToApproved() {
        LocalDateTime old = LocalDateTime.now().minusDays(1);
        CoachApplication app = CoachApplication.builder()
                .id(1L).fullName("Alice").email("a@x.com")
                .status("REJECTED")
                .reviewedAt(old)
                .build();

        app.approve();

        assertThat(app.getStatus()).isEqualTo("APPROVED");
        assertThat(app.getReviewedAt()).isAfter(old);
    }

    @Test
    @DisplayName("approve() throws IllegalStateException when already APPROVED")
    void approve_throwsWhenAlreadyApproved() {
        CoachApplication app = CoachApplication.builder()
                .id(1L).status("APPROVED").build();

        assertThatThrownBy(app::approve)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("already approved");
    }

    // ─── reject(reason) ───

    @Test
    @DisplayName("reject(reason) flips status, captures admin notes, stamps reviewedAt")
    void reject_setsAllRejectionFields() {
        CoachApplication app = CoachApplication.builder()
                .id(1L).fullName("Bob").email("b@x.com")
                .status("APPLIED")
                .build();

        app.reject("Not enough coaching experience");

        assertThat(app.getStatus()).isEqualTo("REJECTED");
        assertThat(app.getAdminNotes()).isEqualTo("Not enough coaching experience");
        assertThat(app.getReviewedAt()).isNotNull();
    }

    @Test
    @DisplayName("reject(null) is valid — admins are not always obliged to supply a reason")
    void reject_acceptsNullReason() {
        CoachApplication app = CoachApplication.builder()
                .id(1L).status("APPLIED").build();

        app.reject(null);

        assertThat(app.getStatus()).isEqualTo("REJECTED");
        assertThat(app.getAdminNotes()).isNull();
        assertThat(app.getReviewedAt()).isNotNull();
    }

    @Test
    @DisplayName("reject() can revoke an APPROVED application (status transitions to REJECTED)")
    void reject_canRevokeApprovedApplication() {
        CoachApplication app = CoachApplication.builder()
                .id(1L).status("APPROVED")
                .reviewedAt(LocalDateTime.now().minusHours(1))
                .build();

        app.reject("Revoked after background check");

        assertThat(app.getStatus()).isEqualTo("REJECTED");
        assertThat(app.getAdminNotes()).isEqualTo("Revoked after background check");
    }

    @Test
    @DisplayName("reject() throws IllegalStateException when already REJECTED")
    void reject_throwsWhenAlreadyRejected() {
        CoachApplication app = CoachApplication.builder()
                .id(1L).status("REJECTED").build();

        assertThatThrownBy(() -> app.reject("second thoughts"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("already rejected");
    }
}
