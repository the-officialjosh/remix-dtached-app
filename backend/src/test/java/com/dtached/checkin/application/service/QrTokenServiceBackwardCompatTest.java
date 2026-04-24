package com.dtached.checkin.application.service;

import com.dtached.checkin.domain.entity.QrSigningSecret;
import com.dtached.checkin.domain.entity.QrSigningSecretStatus;
import com.dtached.checkin.infrastructure.repository.QrSigningSecretRepository;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Locks the legacy 3-segment token contract in place (issue #795 H.2).
 *
 * <p>We cannot break existing tokens in the wild when the rotational format
 * ships. These tests verify that a {@link QrTokenService} wired with a DB
 * repo still:
 * <ul>
 *   <li>produces 4-segment tokens when the repo returns an ACTIVE secret,</li>
 *   <li>verifies legacy 3-segment tokens against the env-var fallback,</li>
 *   <li>rejects rotational tokens whose referenced label is REVOKED.</li>
 * </ul>
 */
class QrTokenServiceBackwardCompatTest {

    private static final String FALLBACK = "env-fallback-secret-for-legacy-tokens";

    @Test
    void signProducesFourSegments_whenActiveSecretPresent() {
        QrSigningSecretRepository repo = Mockito.mock(QrSigningSecretRepository.class);
        QrSigningSecret active = QrSigningSecret.builder()
                .id(1L)
                .label("20260424-120000-primary")
                .secretValue("rotational-secret")
                .status(QrSigningSecretStatus.ACTIVE)
                .activatedAt(LocalDateTime.now())
                .build();
        Mockito.when(repo.findByStatus(QrSigningSecretStatus.ACTIVE))
                .thenReturn(Optional.of(active));
        Mockito.when(repo.findByLabel("20260424-120000-primary"))
                .thenReturn(Optional.of(active));

        QrTokenService svc = new QrTokenService(FALLBACK, repo, null);
        long exp = 1_800_000_000L + 3600;
        String token = svc.sign(42L, exp);

        String[] parts = token.split("\\.", -1);
        assertThat(parts).hasSize(4);
        assertThat(parts[0]).isEqualTo("20260424-120000-primary");

        QrTokenService.TokenClaims claims = svc.verify(token, 1_800_000_000L);
        assertThat(claims.qrId()).isEqualTo(42L);
    }

    @Test
    void legacyThreeSegmentToken_stillVerifies() {
        // No repo → sign uses fallback, produces 3-segment token.
        QrTokenService legacy = new QrTokenService(FALLBACK, null, null);
        long exp = 1_800_000_000L + 3600;
        String legacyToken = legacy.sign(7L, exp);
        assertThat(legacyToken.split("\\.", -1)).hasSize(3);

        // A service wired with a repo (but no ACTIVE secret) must still accept
        // that legacy token using the fallback secret.
        QrSigningSecretRepository repo = Mockito.mock(QrSigningSecretRepository.class);
        Mockito.when(repo.findByStatus(QrSigningSecretStatus.ACTIVE))
                .thenReturn(Optional.empty());
        QrTokenService rotational = new QrTokenService(FALLBACK, repo, null);

        QrTokenService.TokenClaims claims = rotational.verify(legacyToken, 1_800_000_000L);
        assertThat(claims.qrId()).isEqualTo(7L);
    }

    @Test
    void rotationalToken_rejectedWhenLabelRevoked() {
        QrSigningSecretRepository repo = Mockito.mock(QrSigningSecretRepository.class);
        QrSigningSecret active = QrSigningSecret.builder()
                .id(1L)
                .label("label-a")
                .secretValue("secret-a")
                .status(QrSigningSecretStatus.ACTIVE)
                .activatedAt(LocalDateTime.now())
                .build();
        Mockito.when(repo.findByStatus(QrSigningSecretStatus.ACTIVE))
                .thenReturn(Optional.of(active));

        QrTokenService signer = new QrTokenService(FALLBACK, repo, null);
        long exp = 1_800_000_000L + 3600;
        String token = signer.sign(3L, exp);

        // Now simulate the secret being revoked between sign and verify.
        QrSigningSecret revoked = QrSigningSecret.builder()
                .id(1L)
                .label("label-a")
                .secretValue("secret-a")
                .status(QrSigningSecretStatus.REVOKED)
                .activatedAt(LocalDateTime.now())
                .build();
        Mockito.when(repo.findByLabel("label-a"))
                .thenReturn(Optional.of(revoked));

        assertThatThrownBy(() -> signer.verify(token, 1_800_000_000L))
                .isInstanceOf(QrTokenService.InvalidTokenException.class);
    }

    @Test
    void rotationalToken_acceptedWhenLabelDeprecated() {
        QrSigningSecretRepository repo = Mockito.mock(QrSigningSecretRepository.class);
        QrSigningSecret active = QrSigningSecret.builder()
                .id(1L)
                .label("label-b")
                .secretValue("secret-b")
                .status(QrSigningSecretStatus.ACTIVE)
                .activatedAt(LocalDateTime.now())
                .build();
        Mockito.when(repo.findByStatus(QrSigningSecretStatus.ACTIVE))
                .thenReturn(Optional.of(active));

        QrTokenService signer = new QrTokenService(FALLBACK, repo, null);
        long exp = 1_800_000_000L + 3600;
        String token = signer.sign(3L, exp);

        // After a rotation the signing row becomes DEPRECATED but must still verify.
        QrSigningSecret deprecated = QrSigningSecret.builder()
                .id(1L)
                .label("label-b")
                .secretValue("secret-b")
                .status(QrSigningSecretStatus.DEPRECATED)
                .activatedAt(LocalDateTime.now().minusDays(1))
                .deprecatedAt(LocalDateTime.now())
                .build();
        Mockito.when(repo.findByLabel("label-b"))
                .thenReturn(Optional.of(deprecated));

        QrTokenService.TokenClaims claims = signer.verify(token, 1_800_000_000L);
        assertThat(claims.qrId()).isEqualTo(3L);
    }
}
