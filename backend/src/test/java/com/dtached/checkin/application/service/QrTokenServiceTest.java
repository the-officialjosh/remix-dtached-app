package com.dtached.checkin.application.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Pure unit tests for {@link QrTokenService} — no Spring context.
 */
class QrTokenServiceTest {

    private QrTokenService service;

    @BeforeEach
    void setUp() {
        service = new QrTokenService("unit-test-secret-key-0123456789abcdef");
    }

    @Test
    void signAndVerify_roundTrip() {
        long nowEpoch = 1_800_000_000L;
        long exp = nowEpoch + 3600;
        String token = service.sign(42L, exp);

        QrTokenService.TokenClaims claims = service.verify(token, nowEpoch);
        assertThat(claims.qrId()).isEqualTo(42L);
        assertThat(claims.expiresAtEpochSeconds()).isEqualTo(exp);
    }

    @Test
    void verify_rejectsExpiredToken() {
        long issuedAt = 1_800_000_000L;
        long exp = issuedAt + 60;
        String token = service.sign(7L, exp);

        assertThatThrownBy(() -> service.verify(token, exp + 1))
                .isInstanceOf(QrTokenService.InvalidTokenException.class)
                .hasMessageContaining("expired");
    }

    @Test
    void verify_rejectsTamperedPayload() {
        long exp = 1_800_000_000L + 3600;
        String token = service.sign(99L, exp);
        // Swap the id segment: valid signature for 99, but claims 100.
        String tampered = "100" + token.substring(token.indexOf('.'));

        assertThatThrownBy(() -> service.verify(tampered, 1_800_000_000L))
                .isInstanceOf(QrTokenService.InvalidTokenException.class)
                .hasMessageContaining("signature");
    }

    @Test
    void verify_rejectsTamperedSignature() {
        long exp = 1_800_000_000L + 3600;
        String token = service.sign(5L, exp);
        String tampered = token.substring(0, token.length() - 4) + "AAAA";

        assertThatThrownBy(() -> service.verify(tampered, 1_800_000_000L))
                .isInstanceOf(QrTokenService.InvalidTokenException.class);
    }

    @Test
    void verify_rejectsMalformed() {
        assertThatThrownBy(() -> service.verify("nope", 1L))
                .isInstanceOf(QrTokenService.InvalidTokenException.class);
        assertThatThrownBy(() -> service.verify("", 1L))
                .isInstanceOf(QrTokenService.InvalidTokenException.class);
        assertThatThrownBy(() -> service.verify("a.b.c", 1L))
                .isInstanceOf(QrTokenService.InvalidTokenException.class);
    }

    @Test
    void differentSecrets_produceDifferentSignatures() {
        QrTokenService other = new QrTokenService("different-secret-abcdef");
        long exp = 1_800_000_000L + 3600;
        String tokenA = service.sign(1L, exp);
        String tokenB = other.sign(1L, exp);
        assertThat(tokenA).isNotEqualTo(tokenB);

        // Cross-verify must fail.
        assertThatThrownBy(() -> other.verify(tokenA, 1_800_000_000L))
                .isInstanceOf(QrTokenService.InvalidTokenException.class);
    }
}
