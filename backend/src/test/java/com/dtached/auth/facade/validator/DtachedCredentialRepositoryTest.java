package com.dtached.auth.facade.validator;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.dtached.model.UserCredential;
import com.dtached.repository.UserCredentialRepository;
import com.dtached.repository.UserRepository;
import com.yubico.webauthn.RegisteredCredential;
import com.yubico.webauthn.data.ByteArray;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.LoggerFactory;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

/**
 * Locks in the fail-closed behaviour of {@link DtachedCredentialRepository}
 * when stored passkey rows cannot be decoded as valid Yubico credentials
 * (tracks #361).
 *
 * <p>The helper {@code toRegisteredCredential} must return {@link Optional#empty}
 * and emit a WARN log — never throw — whenever either the stored
 * {@code credentialId} or {@code publicKey} can't be parsed as base64url.
 * A silent bypass here would let legacy/corrupt passkeys either crash the
 * login (throwing) or defeat signature verification (returning garbage);
 * both outcomes are unacceptable so we explicitly skip and keep going.
 */
@ExtendWith(MockitoExtension.class)
class DtachedCredentialRepositoryTest {

    @Mock private UserCredentialRepository credentials;
    @Mock private UserRepository users;
    @InjectMocks private DtachedCredentialRepository repository;

    private ListAppender<ILoggingEvent> logAppender;
    private Logger logger;

    @BeforeEach
    void attachLogCapture() {
        logger = (Logger) LoggerFactory.getLogger(DtachedCredentialRepository.class);
        logAppender = new ListAppender<>();
        logAppender.start();
        logger.addAppender(logAppender);
    }

    @AfterEach
    void detachLogCapture() {
        logger.detachAppender(logAppender);
    }

    @Test
    void lookup_returnsCredential_forValidStoredPasskey() {
        ByteArray credentialId = new ByteArray(new byte[]{1, 2, 3, 4});
        UserCredential stored = UserCredential.builder()
                .id(1L).userId(42L)
                .credentialId(credentialId.getBase64Url())
                .publicKey(new ByteArray(new byte[]{5, 6, 7, 8}).getBase64Url())
                .signCount(3L)
                .build();
        when(credentials.findByCredentialId(credentialId.getBase64Url()))
                .thenReturn(Optional.of(stored));

        Optional<RegisteredCredential> result =
                repository.lookup(credentialId, DtachedCredentialRepository.userIdToHandle(42L));

        assertTrue(result.isPresent(), "valid base64url-encoded passkey must resolve");
        assertEquals(credentialId, result.get().getCredentialId());
        assertEquals(3L, result.get().getSignatureCount());
        assertFalse(hasWarn(), "valid passkey must not emit fail-closed WARN");
    }

    @Test
    void lookup_returnsEmptyAndLogsWarn_forNonBase64UrlCredentialId() {
        // '!' is outside base64url's RFC 4648 §5 alphabet; ByteArray.fromBase64Url
        // throws Base64UrlException deterministically here.
        ByteArray queriedId = new ByteArray(new byte[]{9, 9, 9});
        UserCredential stored = UserCredential.builder()
                .id(7L).userId(42L)
                .credentialId("!!not-base64-url!!")
                .publicKey(new ByteArray(new byte[]{5, 6, 7, 8}).getBase64Url())
                .signCount(1L)
                .build();
        when(credentials.findByCredentialId(queriedId.getBase64Url()))
                .thenReturn(Optional.of(stored));

        Optional<RegisteredCredential> result =
                repository.lookup(queriedId, DtachedCredentialRepository.userIdToHandle(42L));

        assertTrue(result.isEmpty(), "malformed credentialId must fail closed to empty");
        assertTrue(hasWarnContaining("cannot be parsed"),
                "fail-closed path must emit a WARN naming the parse failure");
    }

    @Test
    void lookup_returnsEmptyAndLogsWarn_forNonBase64UrlPublicKey() {
        ByteArray credentialId = new ByteArray(new byte[]{1, 2, 3, 4});
        UserCredential stored = UserCredential.builder()
                .id(11L).userId(42L)
                .credentialId(credentialId.getBase64Url())
                .publicKey("!!not-base64-url!!")
                .signCount(1L)
                .build();
        when(credentials.findByCredentialId(credentialId.getBase64Url()))
                .thenReturn(Optional.of(stored));

        Optional<RegisteredCredential> result =
                repository.lookup(credentialId, DtachedCredentialRepository.userIdToHandle(42L));

        assertTrue(result.isEmpty(), "malformed publicKey must fail closed to empty");
        assertTrue(hasWarnContaining("cannot be parsed"),
                "fail-closed path must emit a WARN naming the parse failure");
    }

    /**
     * Documents current behaviour — {@code ByteArray.fromBase64Url("")} returns an
     * empty {@code ByteArray} (not a parse error), and Yubico's
     * {@code RegisteredCredential.builder()} accepts an empty {@code publicKeyCose}
     * without complaint; COSE-shape validation happens later during assertion
     * verification. So an empty stored public key does NOT trigger the fail-closed
     * WARN here — the request would instead fail during signature check, which
     * crashes the specific assertion rather than silently skipping the credential.
     *
     * <p>Follow-up #407 tracks tightening the helper to pre-reject empty publicKey
     * so the fail-closed path handles it uniformly with unparseable inputs.
     */
    @Test
    void lookup_acceptsEmptyPublicKey_forNow() {
        ByteArray credentialId = new ByteArray(new byte[]{1, 2, 3, 4});
        UserCredential stored = UserCredential.builder()
                .id(13L).userId(42L)
                .credentialId(credentialId.getBase64Url())
                .publicKey("")
                .signCount(0L)
                .build();
        when(credentials.findByCredentialId(credentialId.getBase64Url()))
                .thenReturn(Optional.of(stored));

        Optional<RegisteredCredential> result =
                repository.lookup(credentialId, DtachedCredentialRepository.userIdToHandle(42L));

        assertTrue(result.isPresent(), "empty publicKey is currently accepted by the helper");
        assertEquals(0, result.get().getPublicKeyCose().size(),
                "empty input propagates to an empty publicKeyCose — assertion verification will reject it");
    }

    @Test
    void lookup_returnsEmpty_whenStoredCredentialMissing() {
        ByteArray credentialId = new ByteArray(new byte[]{1, 2, 3, 4});
        when(credentials.findByCredentialId(credentialId.getBase64Url()))
                .thenReturn(Optional.empty());

        Optional<RegisteredCredential> result =
                repository.lookup(credentialId, DtachedCredentialRepository.userIdToHandle(42L));

        assertTrue(result.isEmpty());
        assertFalse(hasWarn(), "plain missing row is not a fail-closed event");
    }

    @Test
    void getCredentialIdsForUsername_skipsCredentialsWithMalformedIds() {
        com.dtached.model.User user = com.dtached.model.User.builder()
                .id(42L).email("u@test.com").build();
        UserCredential good = UserCredential.builder()
                .id(1L).userId(42L)
                .credentialId(new ByteArray(new byte[]{1, 2}).getBase64Url())
                .publicKey(new ByteArray(new byte[]{5, 6}).getBase64Url())
                .build();
        UserCredential bad = UserCredential.builder()
                .id(2L).userId(42L)
                .credentialId("!!not-base64-url!!")
                .publicKey(new ByteArray(new byte[]{5, 6}).getBase64Url())
                .build();
        when(users.findByEmail("u@test.com")).thenReturn(Optional.of(user));
        when(credentials.findByUserId(42L)).thenReturn(java.util.List.of(good, bad));

        var descriptors = repository.getCredentialIdsForUsername("u@test.com");

        assertEquals(1, descriptors.size(), "malformed descriptors must be silently dropped");
        assertTrue(hasWarnContaining("not valid base64url"),
                "dropping a descriptor must emit a WARN naming the parse failure");
    }

    private boolean hasWarn() {
        return logAppender.list.stream().anyMatch(e -> e.getLevel() == Level.WARN);
    }

    private boolean hasWarnContaining(String fragment) {
        return logAppender.list.stream()
                .filter(e -> e.getLevel() == Level.WARN)
                .anyMatch(e -> e.getFormattedMessage() != null
                        && e.getFormattedMessage().contains(fragment));
    }
}
