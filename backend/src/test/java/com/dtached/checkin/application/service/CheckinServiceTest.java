package com.dtached.checkin.application.service;

import com.dtached.checkin.api.response.CheckinVerifyResponse;
import com.dtached.checkin.api.response.QrIssueResponse;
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
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CheckinServiceTest {

    @Mock private PlayerEventQrRepository qrRepository;
    private final QrTokenService qrTokenService = new QrTokenService("unit-test-secret-xyz");

    private CheckinService service() {
        return new CheckinService(qrRepository, qrTokenService);
    }

    @Test
    void issue_createsNewRowWhenAbsent() {
        when(qrRepository.findByPlayerEventRegistrationId(11L)).thenReturn(Optional.empty());
        when(qrRepository.save(any(PlayerEventQr.class))).thenAnswer(inv -> {
            PlayerEventQr q = inv.getArgument(0);
            q.setId(500L);
            return q;
        });

        QrIssueResponse resp = service().issue(11L);
        assertThat(resp.getQrId()).isEqualTo(500L);
        assertThat(resp.getToken()).isNotBlank();
        assertThat(resp.getExpiresAt()).isAfter(LocalDateTime.now().minusSeconds(1));
    }

    @Test
    void issue_rotatesExistingRow() {
        PlayerEventQr existing = PlayerEventQr.builder()
                .playerEventRegistrationId(22L)
                .issuedAt(LocalDateTime.now().minusDays(2))
                .expiresAt(LocalDateTime.now().minusDays(1))
                .redeemedAt(LocalDateTime.now().minusDays(1))
                .build();
        existing.setId(77L);

        when(qrRepository.findByPlayerEventRegistrationId(22L)).thenReturn(Optional.of(existing));
        when(qrRepository.save(any(PlayerEventQr.class))).thenAnswer(inv -> inv.getArgument(0));

        QrIssueResponse resp = service().issue(22L);
        assertThat(resp.getQrId()).isEqualTo(77L);
        assertThat(existing.getRedeemedAt()).isNull();
        assertThat(existing.getExpiresAt()).isAfter(LocalDateTime.now());
    }

    @Test
    void issue_rejectsNullRegistration() {
        assertThatThrownBy(() -> service().issue(null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void verify_returnsClaimsForValidToken() {
        PlayerEventQr qr = PlayerEventQr.builder()
                .playerEventRegistrationId(33L)
                .issuedAt(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plusHours(1))
                .build();
        qr.setId(900L);

        long exp = java.time.Instant.now().plusSeconds(3600).getEpochSecond();
        String token = qrTokenService.sign(900L, exp);
        when(qrRepository.findById(900L)).thenReturn(Optional.of(qr));

        CheckinVerifyResponse resp = service().verify(token);
        assertThat(resp.getQrId()).isEqualTo(900L);
        assertThat(resp.getRegistrationId()).isEqualTo(33L);
        assertThat(resp.isAlreadyRedeemed()).isFalse();
    }

    @Test
    void verify_throwsOnBadSignature() {
        assertThatThrownBy(() -> service().verify("1.2.bad"))
                .isInstanceOf(QrTokenService.InvalidTokenException.class);
    }

    @Test
    void redeem_marksRedeemedAtFirstTime() {
        PlayerEventQr qr = PlayerEventQr.builder()
                .playerEventRegistrationId(44L)
                .issuedAt(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plusHours(1))
                .build();
        qr.setId(1000L);

        long exp = java.time.Instant.now().plusSeconds(3600).getEpochSecond();
        String token = qrTokenService.sign(1000L, exp);
        when(qrRepository.findById(1000L)).thenReturn(Optional.of(qr));
        when(qrRepository.save(any(PlayerEventQr.class))).thenAnswer(inv -> inv.getArgument(0));

        CheckinVerifyResponse resp = service().redeem(token);
        assertThat(resp.isAlreadyRedeemed()).isFalse();
        assertThat(resp.getRedeemedAt()).isNotNull();
        assertThat(qr.getRedeemedAt()).isNotNull();
    }

    @Test
    void redeem_isIdempotent() {
        PlayerEventQr qr = PlayerEventQr.builder()
                .playerEventRegistrationId(55L)
                .issuedAt(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plusHours(1))
                .redeemedAt(LocalDateTime.now().minusMinutes(5))
                .build();
        qr.setId(1200L);

        long exp = java.time.Instant.now().plusSeconds(3600).getEpochSecond();
        String token = qrTokenService.sign(1200L, exp);
        when(qrRepository.findById(1200L)).thenReturn(Optional.of(qr));

        CheckinVerifyResponse resp = service().redeem(token);
        assertThat(resp.isAlreadyRedeemed()).isTrue();
        assertThat(resp.getRedeemedAt()).isNotNull();
    }

    @Test
    void redeem_throwsWhenQrMissing() {
        long exp = java.time.Instant.now().plusSeconds(3600).getEpochSecond();
        String token = qrTokenService.sign(9999L, exp);
        when(qrRepository.findById(9999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service().redeem(token))
                .isInstanceOf(EntityNotFoundException.class);
    }
}
