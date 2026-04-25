package com.dtached.player.application.service;

import com.dtached.player.domain.entity.Player;
import com.dtached.player.domain.entity.PlayerPrivacy;
import com.dtached.player.infrastructure.repository.PlayerPrivacyRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link MinorPrivacyService} (D.6, issue #766). Pins:
 * <ul>
 *   <li>Age boundary at exactly 18 (NOT a minor) vs 17.99y (IS a minor).</li>
 *   <li>Null / blank / unparseable / future DOB → unknown, no enforcement.</li>
 *   <li>Persistence hook is best-effort: repo failures do not propagate.</li>
 *   <li>Existing privacy row gets {@code is_minor} and hide_* flags refreshed
 *       for minors but is NOT downgraded once the player ages past 18.</li>
 * </ul>
 */
@ExtendWith(MockitoExtension.class)
class MinorPrivacyServiceTest {

    @Mock private PlayerPrivacyRepository privacyRepository;
    @InjectMocks private MinorPrivacyService service;

    // ── calculateAge ─────────────────────────────────────────────────────────

    @Test
    @DisplayName("calculateAge — exactly 18 today returns 18")
    void calculateAge_exactly18() {
        LocalDate today = LocalDate.of(2026, 4, 24);
        LocalDate dob = today.minusYears(18); // 2008-04-24
        assertThat(service.calculateAge(dob.toString(), today)).contains(18);
    }

    @Test
    @DisplayName("calculateAge — one day before 18th birthday returns 17")
    void calculateAge_dayBefore18() {
        LocalDate today = LocalDate.of(2026, 4, 24);
        LocalDate dob = today.minusYears(18).plusDays(1); // 2008-04-25
        assertThat(service.calculateAge(dob.toString(), today)).contains(17);
    }

    @Test
    @DisplayName("calculateAge — one day after 18th birthday returns 18")
    void calculateAge_dayAfter18() {
        LocalDate today = LocalDate.of(2026, 4, 24);
        LocalDate dob = today.minusYears(18).minusDays(1);
        assertThat(service.calculateAge(dob.toString(), today)).contains(18);
    }

    @Test
    @DisplayName("calculateAge — null/blank/unparseable/future returns empty")
    void calculateAge_invalidInputs() {
        LocalDate today = LocalDate.of(2026, 4, 24);
        assertThat(service.calculateAge(null, today)).isEmpty();
        assertThat(service.calculateAge("", today)).isEmpty();
        assertThat(service.calculateAge("   ", today)).isEmpty();
        assertThat(service.calculateAge("not-a-date", today)).isEmpty();
        assertThat(service.calculateAge("2099-01-01", today)).isEmpty();
    }

    // ── isMinor ──────────────────────────────────────────────────────────────

    @Test
    @DisplayName("isMinor — null player or unknown DOB returns false (do not assume)")
    void isMinor_unknownDob() {
        assertThat(service.isMinor(null)).isFalse();
        assertThat(service.isMinor(Player.builder().id(1L).dob(null).build())).isFalse();
        assertThat(service.isMinor(Player.builder().id(1L).dob("garbage").build())).isFalse();
    }

    // ── enforceMinorDefaults ─────────────────────────────────────────────────

    @Test
    @DisplayName("enforceMinorDefaults — minor with no row → inserts row with isMinor + all hide flags TRUE")
    void enforce_minorNoRow_inserts() {
        Player p = Player.builder().id(42L).dob(LocalDate.now().minusYears(15).toString()).build();
        when(privacyRepository.findByPlayerId(42L)).thenReturn(Optional.empty());

        service.enforceMinorDefaults(p);

        ArgumentCaptor<PlayerPrivacy> captor = ArgumentCaptor.forClass(PlayerPrivacy.class);
        verify(privacyRepository).save(captor.capture());
        PlayerPrivacy saved = captor.getValue();
        assertThat(saved.getIsMinor()).isTrue();
        assertThat(saved.getHideDob()).isTrue();
        assertThat(saved.getHideCity()).isTrue();
        assertThat(saved.getHideHeightWeight()).isTrue();
        assertThat(saved.getHideParentContact()).isTrue();
        assertThat(saved.getPlayer()).isSameAs(p);
    }

    @Test
    @DisplayName("enforceMinorDefaults — adult with no row → no insert (PublicDtoFilter handles default)")
    void enforce_adultNoRow_noop() {
        Player p = Player.builder().id(42L).dob(LocalDate.now().minusYears(25).toString()).build();
        when(privacyRepository.findByPlayerId(42L)).thenReturn(Optional.empty());

        service.enforceMinorDefaults(p);

        verify(privacyRepository, never()).save(any());
    }

    @Test
    @DisplayName("enforceMinorDefaults — minor with adult-flagged existing row → re-applies hide flags")
    void enforce_minorExistingAdultRow_refreshes() {
        Player p = Player.builder().id(42L).dob(LocalDate.now().minusYears(10).toString()).build();
        PlayerPrivacy existing = PlayerPrivacy.builder()
                .player(p).isMinor(false)
                .hideDob(false).hideCity(false).hideHeightWeight(false).hideParentContact(false)
                .build();
        when(privacyRepository.findByPlayerId(42L)).thenReturn(Optional.of(existing));

        service.enforceMinorDefaults(p);

        verify(privacyRepository).save(existing);
        assertThat(existing.getIsMinor()).isTrue();
        assertThat(existing.getHideDob()).isTrue();
        assertThat(existing.getHideCity()).isTrue();
        assertThat(existing.getHideHeightWeight()).isTrue();
    }

    @Test
    @DisplayName("enforceMinorDefaults — adult with existing minor row → flips isMinor false but does NOT downgrade hide flags")
    void enforce_adultExistingMinorRow_flipsIsMinor() {
        Player p = Player.builder().id(42L).dob(LocalDate.now().minusYears(20).toString()).build();
        PlayerPrivacy existing = PlayerPrivacy.builder()
                .player(p).isMinor(true)
                .hideDob(true).hideCity(true).hideHeightWeight(true)
                .build();
        when(privacyRepository.findByPlayerId(42L)).thenReturn(Optional.of(existing));

        service.enforceMinorDefaults(p);

        verify(privacyRepository).save(existing);
        assertThat(existing.getIsMinor()).isFalse();
        // hide_* remain TRUE — admin keeps manual control.
        assertThat(existing.getHideDob()).isTrue();
    }

    @Test
    @DisplayName("enforceMinorDefaults — null id is no-op (entity not yet persisted)")
    void enforce_nullId_noop() {
        service.enforceMinorDefaults(Player.builder().dob("2010-01-01").build());
        verify(privacyRepository, never()).findByPlayerId(any());
        verify(privacyRepository, never()).save(any());
    }

    @Test
    @DisplayName("enforceMinorDefaults — repo failure is swallowed (best-effort)")
    void enforce_repoFailure_swallowed() {
        Player p = Player.builder().id(42L).dob(LocalDate.now().minusYears(15).toString()).build();
        when(privacyRepository.findByPlayerId(42L)).thenThrow(new RuntimeException("db down"));

        // Should not throw.
        service.enforceMinorDefaults(p);
    }
}
