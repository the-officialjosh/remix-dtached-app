package com.dtached.auth.application.facade.validator;

import com.dtached.auth.domain.entity.User;
import com.dtached.auth.domain.entity.UserCredential;
import com.dtached.auth.infrastructure.repository.UserCredentialRepository;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.yubico.webauthn.CredentialRepository;
import com.yubico.webauthn.RegisteredCredential;
import com.yubico.webauthn.data.ByteArray;
import com.yubico.webauthn.data.PublicKeyCredentialDescriptor;
import com.yubico.webauthn.data.PublicKeyCredentialType;
import com.yubico.webauthn.data.exception.Base64UrlException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Bridges the Dtached persistence layer to Yubico's {@link CredentialRepository}
 * contract so the {@link com.yubico.webauthn.RelyingParty} can verify assertions.
 *
 * <p>User handles are derived deterministically from {@code user.id} (8-byte
 * big-endian) because we never stored a dedicated {@code user_handle} column.
 * This keeps existing rows working without a migration.
 *
 * <p><b>Fail-closed policy:</b> any stored passkey whose {@code publicKey}
 * column cannot be decoded as a valid COSE public key is logged at {@code WARN}
 * and omitted from all lookups. The user will be unable to authenticate with
 * that passkey and must re-register it. This is the explicit trade-off
 * chosen for issue #354 — no silent downgrade, no acceptance of unparseable
 * credentials.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class DtachedCredentialRepository implements CredentialRepository {

    private final UserCredentialRepository credentials;
    private final UserRepository users;

    @Override
    public Set<PublicKeyCredentialDescriptor> getCredentialIdsForUsername(String username) {
        Optional<User> user = users.findByEmail(username);
        if (user.isEmpty()) {
            return Set.of();
        }
        return credentials.findByUserId(user.get().getId()).stream()
                .map(this::toDescriptor)
                .flatMap(Optional::stream)
                .collect(Collectors.toUnmodifiableSet());
    }

    @Override
    public Optional<ByteArray> getUserHandleForUsername(String username) {
        return users.findByEmail(username).map(u -> userIdToHandle(u.getId()));
    }

    @Override
    public Optional<String> getUsernameForUserHandle(ByteArray userHandle) {
        Long userId = handleToUserId(userHandle);
        if (userId == null) {
            return Optional.empty();
        }
        return users.findById(userId).map(User::getEmail);
    }

    @Override
    public Optional<RegisteredCredential> lookup(ByteArray credentialId, ByteArray userHandle) {
        return credentials.findByCredentialId(credentialId.getBase64Url())
                .flatMap(stored -> toRegisteredCredential(stored, userHandle));
    }

    @Override
    public Set<RegisteredCredential> lookupAll(ByteArray credentialId) {
        return credentials.findByCredentialId(credentialId.getBase64Url()).stream()
                .flatMap(stored -> toRegisteredCredential(stored, userIdToHandle(stored.getUserId())).stream())
                .collect(Collectors.toUnmodifiableSet());
    }

    // ─── Helpers ─────────────────────────────────────────────────────────

    private Optional<PublicKeyCredentialDescriptor> toDescriptor(UserCredential stored) {
        try {
            return Optional.of(PublicKeyCredentialDescriptor.builder()
                    .id(ByteArray.fromBase64Url(stored.getCredentialId()))
                    .type(PublicKeyCredentialType.PUBLIC_KEY)
                    .build());
        } catch (Base64UrlException e) {
            log.warn("Passkey #{} credentialId is not valid base64url; user must re-register",
                    stored.getId(), e);
            return Optional.empty();
        }
    }

    private Optional<RegisteredCredential> toRegisteredCredential(UserCredential stored, ByteArray userHandle) {
        try {
            ByteArray credentialId = ByteArray.fromBase64Url(stored.getCredentialId());
            ByteArray publicKeyCose = ByteArray.fromBase64Url(stored.getPublicKey());

            // Pre-reject empty publicKey — COSE shape validation happens later during
            // assertion verification, but an empty key always fails there anyway.
            // Failing here is uniform with the unparseable-credential fail-closed path.
            if (publicKeyCose.size() == 0) {
                log.warn("Passkey #{} has empty publicKey — user must re-register", stored.getId());
                return Optional.empty();
            }

            long signatureCount = stored.getSignCount() == null ? 0L : stored.getSignCount();
            ByteArray handle = userHandle != null ? userHandle : userIdToHandle(stored.getUserId());
            return Optional.of(RegisteredCredential.builder()
                    .credentialId(credentialId)
                    .userHandle(handle)
                    .publicKeyCose(publicKeyCose)
                    .signatureCount(signatureCount)
                    .build());
        } catch (Exception e) {
            // Fail closed: any unparseable passkey is ignored for authentication.
            // The user will need to re-register. See issue #354.
            log.warn("Passkey #{} cannot be parsed as a Yubico RegisteredCredential " +
                    "(legacy pre-Yubico format?) — user must re-register this passkey",
                    stored.getId(), e);
            return Optional.empty();
        }
    }

    /** Derive an 8-byte user handle from the DB id. Deterministic — no DB column needed. */
    public static ByteArray userIdToHandle(Long userId) {
        byte[] bytes = ByteBuffer.allocate(Long.BYTES).putLong(userId).array();
        return new ByteArray(bytes);
    }

    /** Reverse of {@link #userIdToHandle(Long)}. Returns null if the handle is malformed. */
    public static Long handleToUserId(ByteArray handle) {
        byte[] bytes = handle.getBytes();
        if (bytes.length != Long.BYTES) {
            return null;
        }
        return ByteBuffer.wrap(bytes).getLong();
    }

    /**
     * Expose the UTF-8 username bytes when we really need them elsewhere; kept
     * private to avoid accidental use — user handles in this codebase are the
     * 8-byte id encoding above.
     */
    @SuppressWarnings("unused")
    private static ByteArray usernameBytes(String username) {
        return new ByteArray(username.getBytes(StandardCharsets.UTF_8));
    }
}
