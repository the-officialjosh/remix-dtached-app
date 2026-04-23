package com.dtached.uniform.application.service;

import org.junit.jupiter.api.Test;

import static com.dtached.uniform.domain.enums.UniformRequestStatus.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UniformStatusMachineTest {

    private final UniformStatusMachine sm = new UniformStatusMachine();

    @Test
    void draft_can_transition_to_pending() {
        assertThat(sm.canTransition(DRAFT, PENDING)).isTrue();
    }

    @Test
    void pending_can_transition_to_quoted_or_cancelled() {
        assertThat(sm.canTransition(PENDING, QUOTED)).isTrue();
        assertThat(sm.canTransition(PENDING, CANCELLED)).isTrue();
    }

    @Test
    void quoted_can_transition_to_paid_or_quote_declined_or_quoted_again() {
        assertThat(sm.canTransition(QUOTED, PAID)).isTrue();
        assertThat(sm.canTransition(QUOTED, QUOTE_DECLINED)).isTrue();
        assertThat(sm.canTransition(QUOTED, QUOTED)).isTrue();
    }

    @Test
    void paid_advances_through_production_shipped_delivered() {
        assertThat(sm.canTransition(PAID, IN_PRODUCTION)).isTrue();
        assertThat(sm.canTransition(IN_PRODUCTION, SHIPPED)).isTrue();
        assertThat(sm.canTransition(SHIPPED, DELIVERED)).isTrue();
    }

    @Test
    void delivered_and_cancelled_are_terminal() {
        assertThat(sm.canTransition(DELIVERED, IN_PRODUCTION)).isFalse();
        assertThat(sm.canTransition(CANCELLED, PENDING)).isFalse();
    }

    @Test
    void draft_cannot_skip_to_paid() {
        assertThat(sm.canTransition(DRAFT, PAID)).isFalse();
    }

    @Test
    void assertTransition_throws_on_illegal() {
        assertThatThrownBy(() -> sm.assertTransition(DRAFT, PAID))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("DRAFT")
                .hasMessageContaining("PAID");
    }

    @Test
    void cancel_allowed_from_any_non_terminal_state() {
        assertThat(sm.canTransition(DRAFT, CANCELLED)).isTrue();
        assertThat(sm.canTransition(PENDING, CANCELLED)).isTrue();
        assertThat(sm.canTransition(QUOTED, CANCELLED)).isTrue();
        assertThat(sm.canTransition(PAID, CANCELLED)).isTrue();
        assertThat(sm.canTransition(IN_PRODUCTION, CANCELLED)).isTrue();
        assertThat(sm.canTransition(SHIPPED, CANCELLED)).isTrue();
    }
}
