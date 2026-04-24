package com.dtached.checkin.application.service;

import com.dtached.checkin.domain.entity.PlayerEventQr;
import com.dtached.checkin.infrastructure.repository.PlayerEventQrRepository;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class QrTokenRevocationServiceTest {

    @Mock private PlayerEventQrRepository qrRepository;

    @InjectMocks private QrTokenRevocationService service;

    @Test
    void revoke_setsFieldsAndSaves() {
        PlayerEventQr qr = PlayerEventQr.builder()
                .playerEventRegistrationId(10L)
                .issuedAt(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plusHours(24))
                .build();
        qr.setId(5L);
        when(qrRepository.findById(5L)).thenReturn(Optional.of(qr));
        when(qrRepository.save(any(PlayerEventQr.class))).thenAnswer(i -> i.getArgument(0));

        service.revoke(5L, 99L, "operator-invalidated");

        assertThat(qr.getRevokedAt()).isNotNull();
        assertThat(qr.getRevokedByUserId()).isEqualTo(99L);
        assertThat(qr.getRevokedReason()).isEqualTo("operator-invalidated");
        verify(qrRepository, times(1)).save(qr);
    }

    @Test
    void revoke_isIdempotent() {
        LocalDateTime already = LocalDateTime.now().minusMinutes(5);
        PlayerEventQr qr = PlayerEventQr.builder()
                .playerEventRegistrationId(10L)
                .issuedAt(LocalDateTime.now().minusHours(1))
                .expiresAt(LocalDateTime.now().plusHours(24))
                .revokedAt(already)
                .revokedByUserId(1L)
                .revokedReason("first")
                .build();
        qr.setId(6L);
        when(qrRepository.findById(6L)).thenReturn(Optional.of(qr));

        service.revoke(6L, 2L, "second");

        // Original state preserved; no extra save.
        assertThat(qr.getRevokedAt()).isEqualTo(already);
        assertThat(qr.getRevokedByUserId()).isEqualTo(1L);
        assertThat(qr.getRevokedReason()).isEqualTo("first");
        verify(qrRepository, never()).save(any());
    }

    @Test
    void revoke_missingRowThrows() {
        when(qrRepository.findById(123L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.revoke(123L, 1L, "reason"))
                .isInstanceOf(EntityNotFoundException.class);
    }

    @Test
    void isRevoked_returnsTrueWhenRevokedAtSet() {
        PlayerEventQr qr = PlayerEventQr.builder()
                .playerEventRegistrationId(10L)
                .issuedAt(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plusHours(24))
                .revokedAt(LocalDateTime.now())
                .build();
        qr.setId(7L);
        when(qrRepository.findById(7L)).thenReturn(Optional.of(qr));
        when(qrRepository.findByIdAndRevokedAtIsNull(7L)).thenReturn(Optional.empty());

        assertThat(service.isRevoked(7L)).isTrue();
    }

    @Test
    void isRevoked_returnsFalseWhenNotRevoked() {
        PlayerEventQr qr = PlayerEventQr.builder()
                .playerEventRegistrationId(10L)
                .issuedAt(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plusHours(24))
                .build();
        qr.setId(8L);
        when(qrRepository.findById(8L)).thenReturn(Optional.of(qr));
        when(qrRepository.findByIdAndRevokedAtIsNull(8L)).thenReturn(Optional.of(qr));

        assertThat(service.isRevoked(8L)).isFalse();
    }
}
