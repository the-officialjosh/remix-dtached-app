package com.dtached.registration.application.eligibility;

import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.event.infrastructure.repository.EventRepository;
import com.dtached.player.domain.entity.Player;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.registration.application.eligibility.rules.ApprovalRule;
import com.dtached.registration.application.eligibility.rules.CardTierRule;
import com.dtached.registration.application.eligibility.rules.DuplicateRegistrationRule;
import com.dtached.registration.application.eligibility.rules.PaymentStatusRule;
import com.dtached.registration.domain.entity.PlayerEventRegistration;
import com.dtached.registration.infrastructure.repository.PlayerEventRegistrationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EligibilityServiceTest {

    @Mock private PlayerRepository playerRepository;
    @Mock private EventRepository eventRepository;
    @Mock private PlayerEventRegistrationRepository registrationRepository;

    private EligibilityService service;

    @BeforeEach
    void setUp() {
        // Rules are registered in the natural order — ApprovalRule, CardTierRule,
        // DuplicateRegistrationRule, PaymentStatusRule — matching Spring's injection order.
        List<EligibilityRule> rules = List.of(
                new ApprovalRule(),
                new CardTierRule(),
                new DuplicateRegistrationRule(registrationRepository),
                new PaymentStatusRule(registrationRepository));
        service = new EligibilityService(playerRepository, eventRepository, rules);
    }

    private Player player(long id, int tier) {
        Player p = Player.builder().firstName("A").lastName("B").activeCardTier(tier).build();
        p.setId(id);
        return p;
    }

    private TournamentEvent event(long id, String status, int requiredTier) {
        TournamentEvent e = TournamentEvent.builder()
                .name("E").startDate(java.time.LocalDate.now()).endDate(java.time.LocalDate.now())
                .status(status).requiredCardTier(requiredTier).build();
        e.setId(id);
        return e;
    }

    @Test
    void check_approvesWhenAllRulesPass() {
        when(playerRepository.findById(1L)).thenReturn(Optional.of(player(1L, 2)));
        when(eventRepository.findById(10L)).thenReturn(Optional.of(event(10L, "PUBLISHED", 2)));
        when(registrationRepository.existsByPlayer_IdAndEvent_Id(1L, 10L)).thenReturn(false);
        when(registrationRepository.findByPlayer_IdAndEvent_Id(1L, 10L)).thenReturn(Optional.empty());

        EligibilityResult result = service.check(1L, 10L);
        assertThat(result.approved()).isTrue();
        assertThat(result.reasons()).isEmpty();
    }

    @Test
    void check_deniesWhenEventNotPublished() {
        when(playerRepository.findById(1L)).thenReturn(Optional.of(player(1L, 3)));
        when(eventRepository.findById(10L)).thenReturn(Optional.of(event(10L, "DRAFT", 1)));
        when(registrationRepository.existsByPlayer_IdAndEvent_Id(1L, 10L)).thenReturn(false);
        when(registrationRepository.findByPlayer_IdAndEvent_Id(1L, 10L)).thenReturn(Optional.empty());

        EligibilityResult result = service.check(1L, 10L);
        assertThat(result.approved()).isFalse();
        assertThat(result.reasons()).contains(EligibilityReason.EVENT_NOT_PUBLISHED);
    }

    @Test
    void check_deniesWhenCardTierInsufficient() {
        when(playerRepository.findById(1L)).thenReturn(Optional.of(player(1L, 1)));
        when(eventRepository.findById(10L)).thenReturn(Optional.of(event(10L, "PUBLISHED", 3)));
        when(registrationRepository.existsByPlayer_IdAndEvent_Id(1L, 10L)).thenReturn(false);
        when(registrationRepository.findByPlayer_IdAndEvent_Id(1L, 10L)).thenReturn(Optional.empty());

        EligibilityResult result = service.check(1L, 10L);
        assertThat(result.approved()).isFalse();
        assertThat(result.reasons()).contains(EligibilityReason.CARD_TIER_INSUFFICIENT);
    }

    @Test
    void check_deniesWhenDuplicateRegistration() {
        when(playerRepository.findById(1L)).thenReturn(Optional.of(player(1L, 2)));
        when(eventRepository.findById(10L)).thenReturn(Optional.of(event(10L, "PUBLISHED", 1)));
        when(registrationRepository.existsByPlayer_IdAndEvent_Id(1L, 10L)).thenReturn(true);
        when(registrationRepository.findByPlayer_IdAndEvent_Id(1L, 10L)).thenReturn(Optional.empty());

        EligibilityResult result = service.check(1L, 10L);
        assertThat(result.approved()).isFalse();
        assertThat(result.reasons()).containsExactly(EligibilityReason.DUPLICATE_REGISTRATION);
    }

    @Test
    void check_deniesWhenPaymentOutstanding() {
        PlayerEventRegistration pendingReg = PlayerEventRegistration.builder()
                .paymentStatus("PENDING")
                .build();

        when(playerRepository.findById(1L)).thenReturn(Optional.of(player(1L, 2)));
        when(eventRepository.findById(10L)).thenReturn(Optional.of(event(10L, "PUBLISHED", 1)));
        when(registrationRepository.existsByPlayer_IdAndEvent_Id(1L, 10L)).thenReturn(false);
        when(registrationRepository.findByPlayer_IdAndEvent_Id(1L, 10L)).thenReturn(Optional.of(pendingReg));

        EligibilityResult result = service.check(1L, 10L);
        assertThat(result.approved()).isFalse();
        assertThat(result.reasons()).contains(EligibilityReason.PAYMENT_OUTSTANDING);
    }

    @Test
    void check_collectsMultipleReasons() {
        when(playerRepository.findById(1L)).thenReturn(Optional.of(player(1L, 1)));
        when(eventRepository.findById(10L)).thenReturn(Optional.of(event(10L, "DRAFT", 3)));
        when(registrationRepository.existsByPlayer_IdAndEvent_Id(1L, 10L)).thenReturn(true);
        when(registrationRepository.findByPlayer_IdAndEvent_Id(1L, 10L)).thenReturn(Optional.empty());

        EligibilityResult result = service.check(1L, 10L);
        assertThat(result.approved()).isFalse();
        assertThat(result.reasons()).containsExactlyInAnyOrder(
                EligibilityReason.EVENT_NOT_PUBLISHED,
                EligibilityReason.CARD_TIER_INSUFFICIENT,
                EligibilityReason.DUPLICATE_REGISTRATION);
    }

    @Test
    void check_deniesWhenPlayerMissing() {
        when(playerRepository.findById(404L)).thenReturn(Optional.empty());
        when(eventRepository.findById(10L)).thenReturn(Optional.of(event(10L, "PUBLISHED", 1)));

        EligibilityResult result = service.check(404L, 10L);
        assertThat(result.approved()).isFalse();
        assertThat(result.reasons()).containsExactly(EligibilityReason.PLAYER_NOT_FOUND);
    }

    @Test
    void check_deniesWhenEventMissing() {
        when(playerRepository.findById(1L)).thenReturn(Optional.of(player(1L, 1)));
        when(eventRepository.findById(404L)).thenReturn(Optional.empty());

        EligibilityResult result = service.check(1L, 404L);
        assertThat(result.approved()).isFalse();
        assertThat(result.reasons()).containsExactly(EligibilityReason.EVENT_NOT_FOUND);
    }

    @Test
    void check_deniesWhenBothMissing() {
        EligibilityResult result = service.check(null, null);
        assertThat(result.approved()).isFalse();
        assertThat(result.reasons()).containsExactlyInAnyOrder(
                EligibilityReason.PLAYER_NOT_FOUND,
                EligibilityReason.EVENT_NOT_FOUND);
    }
}
