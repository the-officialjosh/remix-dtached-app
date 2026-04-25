package com.dtached.checkin.application.service;

import com.dtached.checkin.domain.entity.QrSigningSecret;
import com.dtached.checkin.domain.entity.QrSigningSecretStatus;
import com.dtached.checkin.infrastructure.repository.QrSigningSecretRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Optional;

/**
 * Rotates the HMAC signing secret used by {@link QrTokenService} (issue #795 H.2).
 *
 * <p>A rotation is two writes: the current ACTIVE row transitions to DEPRECATED
 * (so in-flight tokens keep verifying during the grace period), and a fresh
 * 256-bit secret is persisted as the new ACTIVE row. Generation uses a
 * {@link SecureRandom} drawn per call — no re-use across rotations.
 */
@Service
@Transactional
@RequiredArgsConstructor
@Slf4j
public class QrTokenRotationService {

    private static final DateTimeFormatter LABEL_FORMAT =
            DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private final QrSigningSecretRepository secretRepository;

    @Value("${app.qr-signing-secret.grace-period-minutes:4320}")
    private int gracePeriodMinutes;

    /**
     * Rotate the ACTIVE secret. The prior ACTIVE row (if any) becomes
     * DEPRECATED so its tokens keep verifying during the configured grace
     * period.
     */
    public RotateResult rotate(Long byUserId) {
        LocalDateTime now = LocalDateTime.now();
        String deprecatedLabel = null;
        Optional<QrSigningSecret> currentActive =
                secretRepository.findByStatus(QrSigningSecretStatus.ACTIVE);
        if (currentActive.isPresent()) {
            QrSigningSecret prior = currentActive.get();
            prior.setStatus(QrSigningSecretStatus.DEPRECATED);
            prior.setDeprecatedAt(now);
            secretRepository.save(prior);
            deprecatedLabel = prior.getLabel();
            log.info("Deprecated QR signing secret label={}", deprecatedLabel);
        }

        String newSecret = generateSecretValue();
        String newLabel = LABEL_FORMAT.format(now) + "-primary";
        QrSigningSecret fresh = QrSigningSecret.builder()
                .label(newLabel)
                .secretValue(newSecret)
                .status(QrSigningSecretStatus.ACTIVE)
                .activatedAt(now)
                .rotatedByUserId(byUserId)
                .build();
        secretRepository.save(fresh);
        log.info("Activated QR signing secret label={} byUserId={}", newLabel, byUserId);
        return new RotateResult(newLabel, deprecatedLabel, gracePeriodMinutes);
    }

    @Transactional(readOnly = true)
    public SecretStatus status() {
        Optional<QrSigningSecret> active =
                secretRepository.findByStatus(QrSigningSecretStatus.ACTIVE);
        List<QrSigningSecret> deprecated = secretRepository.findAllByStatusIn(
                List.of(QrSigningSecretStatus.DEPRECATED));
        List<DeprecatedSecret> deprecatedDtos = new ArrayList<>();
        for (QrSigningSecret s : deprecated) {
            deprecatedDtos.add(new DeprecatedSecret(s.getLabel(), s.getDeprecatedAt()));
        }
        return new SecretStatus(
                active.map(QrSigningSecret::getLabel).orElse(null),
                deprecatedDtos,
                gracePeriodMinutes);
    }

    private static String generateSecretValue() {
        byte[] buf = new byte[32];
        new SecureRandom().nextBytes(buf);
        return Base64.getEncoder().encodeToString(buf);
    }

    public record RotateResult(String newLabel, String deprecatedLabel, int gracePeriodMinutes) {}

    public record SecretStatus(String activeLabel,
                               List<DeprecatedSecret> deprecatedSecrets,
                               int gracePeriodMinutes) {}

    public record DeprecatedSecret(String label, LocalDateTime deprecatedAt) {}
}
