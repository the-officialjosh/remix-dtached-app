package com.dtached.dtached.service;

import com.dtached.dtached.model.User;
import com.dtached.dtached.repository.UserRepository;
import dev.samstevens.totp.code.*;
import dev.samstevens.totp.exceptions.QrGenerationException;
import dev.samstevens.totp.qr.QrData;
import dev.samstevens.totp.qr.ZxingPngQrGenerator;
import dev.samstevens.totp.secret.DefaultSecretGenerator;
import dev.samstevens.totp.secret.SecretGenerator;
import dev.samstevens.totp.time.SystemTimeProvider;
import dev.samstevens.totp.util.Utils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class TotpService {

    private final UserRepository userRepository;
    private final EncryptionService encryptionService;
    private final SecretGenerator secretGenerator = new DefaultSecretGenerator(32);

    /**
     * Generate a new TOTP secret and return the QR code as a data URI.
     */
    public TotpSetupResponse generateSecret(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        String secret = secretGenerator.generate();

        // Save secret encrypted (but don't enable 2FA yet — user must verify first)
        user.setTotpSecret(encryptionService.encrypt(secret));
        userRepository.save(user);

        QrData qrData = new QrData.Builder()
                .label(email)
                .secret(secret)
                .issuer("Dtached")
                .algorithm(HashingAlgorithm.SHA1)
                .digits(6)
                .period(30)
                .build();

        String qrCodeImage;
        try {
            qrCodeImage = Utils.getDataUriForImage(
                    new ZxingPngQrGenerator().generate(qrData),
                    new ZxingPngQrGenerator().getImageMimeType()
            );
        } catch (QrGenerationException e) {
            log.error("Failed to generate QR code", e);
            qrCodeImage = null;
        }

        return new TotpSetupResponse(secret, qrCodeImage);
    }

    /**
     * Verify a TOTP code and enable 2FA if valid.
     */
    public boolean verifyAndEnable(String email, String code) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        if (user.getTotpSecret() == null) {
            throw new RuntimeException("TOTP not set up. Generate a secret first.");
        }

        if (isCodeValid(encryptionService.decrypt(user.getTotpSecret()), code)) {
            user.setTwoFactorEnabled(true);
            userRepository.save(user);
            log.info("2FA enabled for user: {}", email);
            return true;
        }
        return false;
    }

    /**
     * Verify a TOTP code (for login).
     */
    public boolean verifyLoginCode(String email, String code) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));
        return isCodeValid(encryptionService.decrypt(user.getTotpSecret()), code);
    }

    /**
     * Disable 2FA for a user.
     */
    public void disable(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));
        user.setTwoFactorEnabled(false);
        user.setTotpSecret(null);
        userRepository.save(user);
        log.info("2FA disabled for user: {}", email);
    }

    /**
     * Check if 2FA is enabled for a user.
     */
    public boolean is2faEnabled(String email) {
        return userRepository.findByEmail(email)
                .map(User::getTwoFactorEnabled)
                .orElse(false);
    }

    private boolean isCodeValid(String secret, String code) {
        CodeVerifier verifier = new DefaultCodeVerifier(
                new DefaultCodeGenerator(), new SystemTimeProvider()
        );
        return verifier.isValidCode(secret, code);
    }

    public record TotpSetupResponse(String secret, String qrCodeDataUri) {}
}
