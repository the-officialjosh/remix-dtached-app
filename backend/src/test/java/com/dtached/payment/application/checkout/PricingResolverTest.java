package com.dtached.payment.application.checkout;

import com.dtached.payment.domain.entity.PricingTier;
import com.dtached.payment.infrastructure.repository.PricingTierRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

/**
 * Narrow pricing lookup that owns the PricingTier reads. Strategies speak in
 * {@link PricingTierCode} and never touch the repository directly.
 */
@ExtendWith(MockitoExtension.class)
class PricingResolverTest {

    @Mock
    private PricingTierRepository pricingTierRepository;

    @InjectMocks
    private PricingResolver resolver;

    @Test
    void playerCardTierResolvesByDbName() {
        PricingTier tier = PricingTier.builder()
                .id(1L).name("PLAYER_CARD").priceCents(2500).currency("CAD").build();
        when(pricingTierRepository.findByName("PLAYER_CARD"))
                .thenReturn(Optional.of(tier));

        PricingTier result = resolver.requireTier(PricingTierCode.PLAYER_CARD);

        assertThat(result).isSameAs(tier);
    }

    @Test
    void missingTierThrowsIllegalState() {
        when(pricingTierRepository.findByName("PLAYER_CARD"))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> resolver.requireTier(PricingTierCode.PLAYER_CARD))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("PLAYER_CARD");
    }
}
