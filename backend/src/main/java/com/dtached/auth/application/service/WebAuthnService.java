package com.dtached.auth.application.service;

import com.dtached.auth.application.facade.validator.DtachedCredentialRepository;
import com.dtached.auth.application.facade.validator.WebAuthnChallengeStore;
import com.dtached.auth.domain.entity.User;
import com.dtached.auth.domain.entity.UserCredential;
import com.dtached.auth.infrastructure.repository.UserCredentialRepository;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yubico.webauthn.AssertionRequest;
import com.yubico.webauthn.RegistrationResult;
import com.yubico.webauthn.RelyingParty;
import com.yubico.webauthn.StartAssertionOptions;
import com.yubico.webauthn.StartRegistrationOptions;
import com.yubico.webauthn.data.AuthenticatorAttestationResponse;
import com.yubico.webauthn.data.AuthenticatorSelectionCriteria;
import com.yubico.webauthn.data.ByteArray;
import com.yubico.webauthn.data.ClientRegistrationExtensionOutputs;
import com.yubico.webauthn.data.PublicKeyCredential;
import com.yubico.webauthn.data.PublicKeyCredentialCreationOptions;
import com.yubico.webauthn.data.ResidentKeyRequirement;
import com.yubico.webauthn.data.UserIdentity;
import com.yubico.webauthn.data.UserVerificationRequirement;
import com.yubico.webauthn.exception.RegistrationFailedException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Owns the non-login WebAuthn flows: registration begin/finish, list, delete,
 * and the authentication challenge issuer. Login {@code finish} is handled by
 * the {@link com.dtached.auth.application.facade.AuthenticationFacade} via
 * {@link com.dtached.auth.application.facade.validator.WebAuthnValidator}.
 *
 * <p>All ceremony construction and verification goes through Yubico's
 * {@link RelyingParty}. Challenge storage is still handled by
 * {@link WebAuthnChallengeStore} so registration and authentication
 * share eviction + TTL policy.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class WebAuthnService {

    private final UserCredentialRepository credentialRepository;
    private final UserRepository userRepository;
    private final WebAuthnChallengeStore challengeStore;
    private final RelyingParty relyingParty;
    private final ObjectMapper objectMapper;

    /**
     * Begin passkey registration — return the
     * {@link PublicKeyCredentialCreationOptions} serialized to the standard
     * WebAuthn JSON shape that {@code navigator.credentials.create()} expects.
     */
    public Map<String, Object> beginRegistration(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        UserIdentity identity = UserIdentity.builder()
                .name(email)
                .displayName(user.getFirstName() + " " + user.getLastName())
                .id(DtachedCredentialRepository.userIdToHandle(user.getId()))
                .build();

        AuthenticatorSelectionCriteria authenticatorSelection = AuthenticatorSelectionCriteria.builder()
                .residentKey(ResidentKeyRequirement.REQUIRED)
                .userVerification(UserVerificationRequirement.REQUIRED)
                .build();

        PublicKeyCredentialCreationOptions options = relyingParty.startRegistration(
                StartRegistrationOptions.builder()
                        .user(identity)
                        .authenticatorSelection(authenticatorSelection)
                        .timeout(60_000L)
                        .build());

        challengeStore.storeRegistrationRequest(email,
                new WebAuthnChallengeStore.RegistrationCeremony(options, user.getId()));

        return toMap(options);
    }

    /**
     * Complete passkey registration. Yubico verifies the attestation and
     * extracts the COSE public key we store.
     */
    @Transactional
    public boolean finishRegistration(String email, String responseJson, String displayName) {
        Optional<WebAuthnChallengeStore.RegistrationCeremony> ceremony =
                challengeStore.consumeRegistrationRequest(email);
        if (ceremony.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "No pending registration challenge");
        }

        String resolvedDisplayName = (displayName == null || displayName.isBlank())
                ? "Passkey" : displayName;

        PublicKeyCredential<AuthenticatorAttestationResponse, ClientRegistrationExtensionOutputs> response;
        try {
            response = PublicKeyCredential.parseRegistrationResponseJson(responseJson);
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Malformed registration response", e);
        }

        RegistrationResult result;
        try {
            result = relyingParty.finishRegistration(
                    com.yubico.webauthn.FinishRegistrationOptions.builder()
                            .request(ceremony.get().options())
                            .response(response)
                            .build());
        } catch (RegistrationFailedException e) {
            log.warn("WebAuthn registration failed: {}", e.getMessage());
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Registration verification failed", e);
        }

        ByteArray credentialId = result.getKeyId().getId();
        ByteArray publicKeyCose = result.getPublicKeyCose();

        UserCredential cred = UserCredential.builder()
                .userId(ceremony.get().userId())
                .credentialId(credentialId.getBase64Url())
                .publicKey(publicKeyCose.getBase64Url())
                .signCount(result.getSignatureCount())
                .displayName(resolvedDisplayName)
                .build();

        credentialRepository.save(cred);
        log.info("Passkey registered for user #{}: {}", ceremony.get().userId(), resolvedDisplayName);
        return true;
    }

    /**
     * Begin passkey authentication — return the
     * {@link com.yubico.webauthn.data.PublicKeyCredentialRequestOptions}
     * serialized as JSON plus the server-issued challengeId the client
     * must echo back on finish.
     */
    public Map<String, Object> beginAuthentication() {
        AssertionRequest request = relyingParty.startAssertion(StartAssertionOptions.builder()
                .userVerification(UserVerificationRequirement.REQUIRED)
                .timeout(60_000L)
                .build());

        String challengeId = challengeStore.newChallengeId();
        challengeStore.storeAssertionRequest(challengeId, request);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("challengeId", challengeId);
        payload.put("publicKeyCredentialRequestOptions",
                toRequestOptionsMap(request.getPublicKeyCredentialRequestOptions()));
        return payload;
    }

    /**
     * List registered passkeys for a user.
     */
    public List<Map<String, Object>> listCredentials(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        return credentialRepository.findByUserId(user.getId()).stream()
                .map(c -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", c.getId());
                    m.put("displayName", c.getDisplayName());
                    m.put("createdAt", c.getCreatedAt().toString());
                    return m;
                })
                .toList();
    }

    /**
     * Delete a passkey.
     */
    @Transactional
    public void deleteCredential(String email, Long credentialId) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        credentialRepository.deleteByIdAndUserId(credentialId, user.getId());
        log.info("Passkey #{} deleted for user: {}", credentialId, email);
    }

    // ─── Helpers ─────────────────────────────────────────────────────────

    private Map<String, Object> toMap(PublicKeyCredentialCreationOptions options) {
        try {
            // toCredentialsCreateJson() wraps in {"publicKey": ...}; unwrap
            // so the frontend receives a plain options shape.
            Map<String, Object> wrapped = jsonNodeToMap(options.toCredentialsCreateJson());
            Object inner = wrapped.get("publicKey");
            if (inner instanceof Map<?, ?> m) {
                @SuppressWarnings("unchecked")
                Map<String, Object> inner2 = (Map<String, Object>) m;
                return inner2;
            }
            return wrapped;
        } catch (JsonProcessingException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Failed to serialize registration options", e);
        }
    }

    private Map<String, Object> toRequestOptionsMap(com.yubico.webauthn.data.PublicKeyCredentialRequestOptions options) {
        try {
            // toCredentialsGetJson() returns {"publicKey": {...}} — unwrap
            // to the inner object so the frontend gets a plain options shape.
            Map<String, Object> wrapped = jsonNodeToMap(options.toCredentialsGetJson());
            Object inner = wrapped.get("publicKey");
            if (inner instanceof Map<?, ?> m) {
                @SuppressWarnings("unchecked")
                Map<String, Object> inner2 = (Map<String, Object>) m;
                return inner2;
            }
            return wrapped;
        } catch (JsonProcessingException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Failed to serialize assertion options", e);
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> jsonNodeToMap(String json) {
        try {
            // Yubico's JSON output contains the base64url-encoded fields the
            // webauthn-json client library expects. Re-parse as a generic map
            // so we can return it as the response body.
            return objectMapper.readValue(json, Map.class);
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Failed to parse WebAuthn options JSON", e);
        }
    }
}
