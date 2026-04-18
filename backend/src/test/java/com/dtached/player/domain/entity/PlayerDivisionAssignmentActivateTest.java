package com.dtached.player.domain.entity;

import com.dtached.shared.domain.enums.DivisionAssignmentStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import com.dtached.auth.domain.entity.User;

/**
 * Pure Java unit tests for {@link PlayerDivisionAssignment#activate(User)}.
 *
 * <p>No Spring context, no Mockito. Assignments are built via the Lombok builder
 * and assertions are made directly on field values.
 *
 * @see com.dtached.team.application.service.PlayerMembershipService#approvePlayerMembership — calls activate()
 */
class PlayerDivisionAssignmentActivateTest {

    @Test
    @DisplayName("activate() transitions status to ACTIVE and records the approver")
    void activate_setsStatusActiveAndApprovedBy() {
        User approver = User.builder().id(99L).email("coach@test.com").build();
        PlayerDivisionAssignment da = PlayerDivisionAssignment.builder()
                .id(1L)
                .status(DivisionAssignmentStatus.PENDING)
                .build();

        da.activate(approver);

        assertThat(da.getStatus()).isEqualTo(DivisionAssignmentStatus.ACTIVE);
        assertThat(da.getApprovedBy()).isSameAs(approver);
    }

    @Test
    @DisplayName("activate() throws when assignment is not PENDING")
    void activate_throwsWhenNotPending() {
        User approver = User.builder().id(99L).email("coach@test.com").build();
        PlayerDivisionAssignment da = PlayerDivisionAssignment.builder()
                .id(1L)
                .status(DivisionAssignmentStatus.ACTIVE)
                .build();

        assertThatThrownBy(() -> da.activate(approver))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("PENDING");
    }

    @Test
    @DisplayName("activate() throws when approvedBy is null")
    void activate_throwsWhenApproverIsNull() {
        PlayerDivisionAssignment da = PlayerDivisionAssignment.builder()
                .id(1L)
                .status(DivisionAssignmentStatus.PENDING)
                .build();

        assertThatThrownBy(() -> da.activate(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("approvedBy");
    }

    @Test
    @DisplayName("activate() does not mutate fields when it throws (no partial mutation)")
    void activate_noPartialMutationOnThrow() {
        PlayerDivisionAssignment da = PlayerDivisionAssignment.builder()
                .id(1L)
                .status(DivisionAssignmentStatus.REJECTED)
                .approvedBy(null)
                .build();

        User approver = User.builder().id(99L).email("coach@test.com").build();

        assertThatThrownBy(() -> da.activate(approver))
                .isInstanceOf(IllegalStateException.class);

        // State is unchanged — the throw happened before any mutation
        assertThat(da.getStatus()).isEqualTo(DivisionAssignmentStatus.REJECTED);
        assertThat(da.getApprovedBy()).isNull();
    }
}
