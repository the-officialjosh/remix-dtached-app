package com.dtached.registration.application.service;

import com.docusign.esign.client.ApiException;
import com.dtached.player.application.service.PlayerService;
import com.dtached.player.domain.entity.Player;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.io.IOException;

/**
 * Thin facade over the three DocuSign collaborators
 * ({@link DocuSignCredentials}, {@link DocuSignTokenCache},
 * {@link DocuSignEnvelopeService}) plus player lookup via
 * {@link PlayerService}. Preserves the historical public API so
 * {@code DocuSignController} (and tests that target the controller) continue
 * to work without edits.
 *
 * <p>Responsibility split (W7 of epic #656):
 * <ul>
 *     <li>{@link DocuSignCredentials} — config + RSA key material + isConfigured.</li>
 *     <li>{@link DocuSignTokenCache} — OAuth JWT minting and caching.</li>
 *     <li>{@link DocuSignEnvelopeService} — envelope/webhook/sync business logic.</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class DocuSignService {

    private final DocuSignEnvelopeService envelopeService;
    private final PlayerService playerService;

    /**
     * Looks up a Player by the authenticated user's email address.
     * Delegates to {@link PlayerService#findByUserEmail(String)} to avoid
     * duplicate lookup logic.
     */
    public Player getPlayerByEmail(String email) {
        return playerService.findByUserEmail(email);
    }

    public String createEnvelopeAndGetSigningUrl(Player player, String returnUrl)
            throws ApiException, IOException {
        return envelopeService.createEnvelopeAndGetSigningUrl(player, returnUrl);
    }

    public void handleWebhook(String payload, String hmacHeader) {
        envelopeService.handleWebhook(payload, hmacHeader);
    }

    public void markWaiverSigned(Player player) {
        envelopeService.markWaiverSigned(player);
    }

    public void syncWaiverStatus(Player player) {
        envelopeService.syncWaiverStatus(player);
    }
}
