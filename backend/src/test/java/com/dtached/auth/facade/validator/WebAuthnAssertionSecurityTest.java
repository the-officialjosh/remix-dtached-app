package com.dtached.auth.application.facade.validator;

import com.dtached.auth.application.facade.AuthContext;
import com.dtached.auth.application.facade.AuthFailureReason;
import com.dtached.auth.application.facade.CredentialValidator;
import com.dtached.auth.application.facade.WebAuthnCredential;
import com.dtached.auth.domain.entity.User;
import com.dtached.auth.domain.entity.UserCredential;
import com.dtached.auth.infrastructure.repository.UserCredentialRepository;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.yubico.webauthn.AssertionRequest;
import com.yubico.webauthn.CredentialRepository;
import com.yubico.webauthn.RegisteredCredential;
import com.yubico.webauthn.RelyingParty;
import com.yubico.webauthn.StartAssertionOptions;
import com.yubico.webauthn.data.ByteArray;
import com.yubico.webauthn.data.PublicKeyCredentialDescriptor;
import com.yubico.webauthn.data.PublicKeyCredentialType;
import com.yubico.webauthn.data.RelyingPartyIdentity;
import com.yubico.webauthn.data.UserVerificationRequirement;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.Signature;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.util.Base64;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * End-to-end cryptographic security tests for the WebAuthn assertion path.
 *
 * <p>These tests build real ECDSA P-256 key pairs, hand-craft a structurally-
 * correct {@code AuthenticatorData} byte string, sign the assertion bytes the
 * way a real authenticator would, and feed the result through Yubico's
 * {@link RelyingParty#finishAssertion(com.yubico.webauthn.FinishAssertionOptions)}
 * via {@link WebAuthnValidator#validate(WebAuthnCredential)}.
 *
 * <p>The goal is to LOCK IN the guarantees from issue #354 — each test
 * represents an attack vector that the old hand-rolled validator allowed:
 * <ul>
 *   <li>Forged signature (different key)</li>
 *   <li>Replayed or stale sign count</li>
 *   <li>Wrong origin</li>
 *   <li>Wrong RP ID hash in authenticatorData</li>
 *   <li>Unknown credential id</li>
 * </ul>
 *
 * <p>If anyone downgrades the validator back to the old "check that the
 * challenge exists and the credential id is in the DB" shape, these tests
 * will start letting forged assertions through and the build will fail.
 */
class WebAuthnAssertionSecurityTest {

    private static final String RP_ID = "localhost";
    private static final String ORIGIN = "http://localhost";
    private static final long SERVER_SIGN_COUNT_START = 5L;

    private WebAuthnValidator validator;
    private WebAuthnChallengeStore challengeStore;
    private UserCredentialRepository credentialRepository;
    private UserRepository userRepository;
    private RelyingParty relyingParty;

    private KeyPair legitimateKeyPair;
    private KeyPair attackerKeyPair;
    private ByteArray credentialId;
    private UserCredential storedCredential;
    private User storedUser;

    @BeforeEach
    void setUp() throws Exception {
        legitimateKeyPair = newEcKeyPair();
        attackerKeyPair = newEcKeyPair();
        credentialId = new ByteArray(new byte[]{1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16});

        storedUser = User.builder()
                .id(42L)
                .email("victim@test.com")
                .isActive(true)
                .build();

        ByteArray cosePublicKey = coseEcPublicKey((ECPublicKey) legitimateKeyPair.getPublic());
        storedCredential = UserCredential.builder()
                .id(100L)
                .userId(42L)
                .credentialId(credentialId.getBase64Url())
                .publicKey(cosePublicKey.getBase64Url())
                .signCount(SERVER_SIGN_COUNT_START)
                .build();

        credentialRepository = mock(UserCredentialRepository.class);
        userRepository = mock(UserRepository.class);
        when(credentialRepository.findByCredentialId(credentialId.getBase64Url()))
                .thenReturn(Optional.of(storedCredential));
        when(userRepository.findById(42L)).thenReturn(Optional.of(storedUser));

        // Real Yubico RelyingParty with a purpose-built CredentialRepository
        // that exposes our single test credential. No mocking the crypto layer.
        CredentialRepository repo = new CredentialRepository() {
            @Override
            public Set<PublicKeyCredentialDescriptor> getCredentialIdsForUsername(String username) {
                return Set.of(PublicKeyCredentialDescriptor.builder()
                        .id(credentialId)
                        .type(PublicKeyCredentialType.PUBLIC_KEY)
                        .build());
            }
            @Override
            public Optional<ByteArray> getUserHandleForUsername(String username) {
                return Optional.of(userIdHandle(42L));
            }
            @Override
            public Optional<String> getUsernameForUserHandle(ByteArray userHandle) {
                return Optional.of("victim@test.com");
            }
            @Override
            public Optional<RegisteredCredential> lookup(ByteArray credId, ByteArray userHandle) {
                return Optional.of(RegisteredCredential.builder()
                        .credentialId(credentialId)
                        .userHandle(userIdHandle(42L))
                        .publicKeyCose(cosePublicKey)
                        .signatureCount(storedCredential.getSignCount())
                        .build());
            }
            @Override
            public Set<RegisteredCredential> lookupAll(ByteArray credId) {
                return Set.of(RegisteredCredential.builder()
                        .credentialId(credentialId)
                        .userHandle(userIdHandle(42L))
                        .publicKeyCose(cosePublicKey)
                        .signatureCount(storedCredential.getSignCount())
                        .build());
            }
        };

        relyingParty = RelyingParty.builder()
                .identity(RelyingPartyIdentity.builder().id(RP_ID).name("Dtached").build())
                .credentialRepository(repo)
                .origins(Set.of(ORIGIN))
                .allowOriginPort(true)
                .validateSignatureCounter(true)
                .build();

        challengeStore = mock(WebAuthnChallengeStore.class);
        validator = new WebAuthnValidator(relyingParty, challengeStore, credentialRepository, userRepository);
    }

    // ─── Happy path ──────────────────────────────────────────────────────

    @Test
    void validate_acceptsValidAssertion() throws Exception {
        ByteArray challenge = randomBytes(32);
        AssertionRequest req = relyingParty.startAssertion(StartAssertionOptions.builder()
                .username("victim@test.com")
                .userVerification(UserVerificationRequirement.REQUIRED)
                .build());
        // Yubico just generated its own challenge; use that one so clientDataJSON matches.
        ByteArray actualChallenge = req.getPublicKeyCredentialRequestOptions().getChallenge();
        when(challengeStore.consumeAssertionRequest("c1")).thenReturn(Optional.of(req));

        String responseJson = buildAssertion(
                actualChallenge, ORIGIN, RP_ID,
                SERVER_SIGN_COUNT_START + 1, legitimateKeyPair);

        var outcome = validator.validate(new WebAuthnCredential("c1", responseJson, AuthContext.empty()));

        assertInstanceOf(CredentialValidator.ValidationOutcome.Verified.class, outcome);
        // sign count must be updated from the authenticator-signed authenticatorData
        assertEquals(SERVER_SIGN_COUNT_START + 1, storedCredential.getSignCount());
    }

    // ─── Forged assertion ────────────────────────────────────────────────

    @Test
    void validate_rejectsForgedAssertion_signedByDifferentKey() throws Exception {
        AssertionRequest req = relyingParty.startAssertion(StartAssertionOptions.builder()
                .username("victim@test.com")
                .userVerification(UserVerificationRequirement.REQUIRED)
                .build());
        ByteArray actualChallenge = req.getPublicKeyCredentialRequestOptions().getChallenge();
        when(challengeStore.consumeAssertionRequest("c1")).thenReturn(Optional.of(req));

        // ATTACKER knows the credentialId and challenge but does NOT possess
        // the private key. Sign with a different key.
        String responseJson = buildAssertion(
                actualChallenge, ORIGIN, RP_ID,
                SERVER_SIGN_COUNT_START + 1, attackerKeyPair);

        var outcome = validator.validate(new WebAuthnCredential("c1", responseJson, AuthContext.empty()));

        var rejected = assertInstanceOf(CredentialValidator.ValidationOutcome.Rejected.class, outcome);
        assertEquals(AuthFailureReason.INVALID_ASSERTION, rejected.reason(),
                "Forged assertion signed by a different key must be rejected");
    }

    // ─── Replay defense ──────────────────────────────────────────────────

    @Test
    void validate_rejectsReplayedSignCount() throws Exception {
        AssertionRequest req = relyingParty.startAssertion(StartAssertionOptions.builder()
                .username("victim@test.com")
                .userVerification(UserVerificationRequirement.REQUIRED)
                .build());
        ByteArray actualChallenge = req.getPublicKeyCredentialRequestOptions().getChallenge();
        when(challengeStore.consumeAssertionRequest("c1")).thenReturn(Optional.of(req));

        // Stored sign count is 5 — replay with count 3 should fail.
        String responseJson = buildAssertion(
                actualChallenge, ORIGIN, RP_ID,
                SERVER_SIGN_COUNT_START - 2, legitimateKeyPair);

        var outcome = validator.validate(new WebAuthnCredential("c1", responseJson, AuthContext.empty()));

        var rejected = assertInstanceOf(CredentialValidator.ValidationOutcome.Rejected.class, outcome);
        assertEquals(AuthFailureReason.INVALID_ASSERTION, rejected.reason(),
                "Replayed (stale) sign count must be rejected");
    }

    @Test
    void validate_rejectsEqualSignCount() throws Exception {
        AssertionRequest req = relyingParty.startAssertion(StartAssertionOptions.builder()
                .username("victim@test.com")
                .userVerification(UserVerificationRequirement.REQUIRED)
                .build());
        ByteArray actualChallenge = req.getPublicKeyCredentialRequestOptions().getChallenge();
        when(challengeStore.consumeAssertionRequest("c1")).thenReturn(Optional.of(req));

        // Stored sign count is 5 — equal (5) must also fail per WebAuthn spec.
        String responseJson = buildAssertion(
                actualChallenge, ORIGIN, RP_ID,
                SERVER_SIGN_COUNT_START, legitimateKeyPair);

        var outcome = validator.validate(new WebAuthnCredential("c1", responseJson, AuthContext.empty()));

        var rejected = assertInstanceOf(CredentialValidator.ValidationOutcome.Rejected.class, outcome);
        assertEquals(AuthFailureReason.INVALID_ASSERTION, rejected.reason());
    }

    // ─── Unknown credential ──────────────────────────────────────────────

    @Test
    void validate_rejectsAssertionForUnknownCredential() throws Exception {
        AssertionRequest req = relyingParty.startAssertion(StartAssertionOptions.builder()
                .username("victim@test.com")
                .userVerification(UserVerificationRequirement.REQUIRED)
                .build());
        ByteArray actualChallenge = req.getPublicKeyCredentialRequestOptions().getChallenge();
        when(challengeStore.consumeAssertionRequest("c1")).thenReturn(Optional.of(req));

        // Build with a completely different credentialId — Yubico will not
        // find it in the repository.
        ByteArray unknownId = new ByteArray(new byte[]{99, 99, 99, 99, 99, 99, 99, 99});
        String responseJson = buildAssertionWithId(unknownId,
                actualChallenge, ORIGIN, RP_ID,
                SERVER_SIGN_COUNT_START + 1, legitimateKeyPair);

        var outcome = validator.validate(new WebAuthnCredential("c1", responseJson, AuthContext.empty()));

        var rejected = assertInstanceOf(CredentialValidator.ValidationOutcome.Rejected.class, outcome);
        assertEquals(AuthFailureReason.INVALID_ASSERTION, rejected.reason());
    }

    // ─── Origin + RP-ID binding ──────────────────────────────────────────

    @Test
    void validate_rejectsAssertionWithWrongOrigin() throws Exception {
        AssertionRequest req = relyingParty.startAssertion(StartAssertionOptions.builder()
                .username("victim@test.com")
                .userVerification(UserVerificationRequirement.REQUIRED)
                .build());
        ByteArray actualChallenge = req.getPublicKeyCredentialRequestOptions().getChallenge();
        when(challengeStore.consumeAssertionRequest("c1")).thenReturn(Optional.of(req));

        // Client claims they came from evil.example — our RP only trusts http://localhost
        String responseJson = buildAssertion(
                actualChallenge, "https://evil.example", RP_ID,
                SERVER_SIGN_COUNT_START + 1, legitimateKeyPair);

        var outcome = validator.validate(new WebAuthnCredential("c1", responseJson, AuthContext.empty()));

        var rejected = assertInstanceOf(CredentialValidator.ValidationOutcome.Rejected.class, outcome);
        assertEquals(AuthFailureReason.INVALID_ASSERTION, rejected.reason());
    }

    @Test
    void validate_rejectsAssertionWithWrongRelyingPartyId() throws Exception {
        AssertionRequest req = relyingParty.startAssertion(StartAssertionOptions.builder()
                .username("victim@test.com")
                .userVerification(UserVerificationRequirement.REQUIRED)
                .build());
        ByteArray actualChallenge = req.getPublicKeyCredentialRequestOptions().getChallenge();
        when(challengeStore.consumeAssertionRequest("c1")).thenReturn(Optional.of(req));

        // authenticatorData claims an RP-ID hash derived from a DIFFERENT id
        String responseJson = buildAssertion(
                actualChallenge, ORIGIN, "evil.example",
                SERVER_SIGN_COUNT_START + 1, legitimateKeyPair);

        var outcome = validator.validate(new WebAuthnCredential("c1", responseJson, AuthContext.empty()));

        var rejected = assertInstanceOf(CredentialValidator.ValidationOutcome.Rejected.class, outcome);
        assertEquals(AuthFailureReason.INVALID_ASSERTION, rejected.reason());
    }

    // ─── Fixture helpers ─────────────────────────────────────────────────

    private String buildAssertion(ByteArray challenge, String origin, String rpIdForHash,
                                  long signCount, KeyPair signingKey) throws Exception {
        return buildAssertionWithId(credentialId, challenge, origin, rpIdForHash, signCount, signingKey);
    }

    private static String buildAssertionWithId(ByteArray credId,
                                               ByteArray challenge,
                                               String origin,
                                               String rpIdForHash,
                                               long signCount,
                                               KeyPair signingKey) throws Exception {
        // authenticatorData:
        //   32 bytes rpIdHash
        //   1 byte flags (UP=1, UV=1)
        //   4 bytes signCount (big-endian)
        byte[] rpIdHash = sha256(rpIdForHash.getBytes(StandardCharsets.UTF_8));
        ByteBuffer authDataBuf = ByteBuffer.allocate(37);
        authDataBuf.put(rpIdHash);
        authDataBuf.put((byte) 0x05); // UP=1, UV=1
        authDataBuf.putInt((int) signCount);
        byte[] authData = authDataBuf.array();

        // clientDataJSON — challenge must be base64url of the server-issued bytes
        String clientDataJson = "{\"type\":\"webauthn.get\",\"challenge\":\""
                + challenge.getBase64Url()
                + "\",\"origin\":\"" + origin + "\",\"crossOrigin\":false}";
        byte[] clientDataBytes = clientDataJson.getBytes(StandardCharsets.UTF_8);

        // signature = sign(authData || SHA256(clientDataJSON))
        byte[] clientDataHash = sha256(clientDataBytes);
        byte[] toSign = new byte[authData.length + clientDataHash.length];
        System.arraycopy(authData, 0, toSign, 0, authData.length);
        System.arraycopy(clientDataHash, 0, toSign, authData.length, clientDataHash.length);

        Signature sig = Signature.getInstance("SHA256withECDSA");
        sig.initSign(signingKey.getPrivate());
        sig.update(toSign);
        byte[] signature = sig.sign();

        String id = credId.getBase64Url();
        return """
                {
                  "id": "%s",
                  "rawId": "%s",
                  "response": {
                    "authenticatorData": "%s",
                    "clientDataJSON": "%s",
                    "signature": "%s"
                  },
                  "type": "public-key",
                  "clientExtensionResults": {}
                }""".formatted(
                        id,
                        id,
                        b64Url(authData),
                        b64Url(clientDataBytes),
                        b64Url(signature));
    }

    private static KeyPair newEcKeyPair() throws Exception {
        KeyPairGenerator kpg = KeyPairGenerator.getInstance("EC");
        kpg.initialize(new ECGenParameterSpec("secp256r1"));
        return kpg.generateKeyPair();
    }

    /**
     * COSE-encoded EC2 P-256 public key.
     * Map with:
     *   1 (kty) → 2 (EC2)
     *   3 (alg) → -7 (ES256)
     *  -1 (crv) → 1 (P-256)
     *  -2 (x)   → 32-byte X coordinate
     *  -3 (y)   → 32-byte Y coordinate
     * Encoded as CBOR per RFC 8152.
     */
    private static ByteArray coseEcPublicKey(ECPublicKey pk) {
        byte[] x = unsignedBytes(pk.getW().getAffineX(), 32);
        byte[] y = unsignedBytes(pk.getW().getAffineY(), 32);

        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        // CBOR map with 5 entries (major type 5, count=5 → 0xa5)
        out.write(0xa5);
        // 1: 2  → unsigned int key 1 (0x01), value small unsigned 2 (0x02)
        out.write(0x01); out.write(0x02);
        // 3: -7 → unsigned int key 3 (0x03), negative 6 (0x26 = major 1, value 6 → -7)
        out.write(0x03); out.write(0x26);
        // -1: 1  → key -1 encoded (major 1, value 0 → 0x20), value 1 (0x01)
        out.write(0x20); out.write(0x01);
        // -2: x  → key -2 encoded (major 1, value 1 → 0x21), byte-string len 32 (major 2, 24 prefix for 1-byte len)
        out.write(0x21);
        out.write(0x58); out.write(0x20);
        out.writeBytes(x);
        // -3: y  → key -3 encoded (major 1, value 2 → 0x22), byte-string len 32
        out.write(0x22);
        out.write(0x58); out.write(0x20);
        out.writeBytes(y);
        return new ByteArray(out.toByteArray());
    }

    private static byte[] unsignedBytes(BigInteger bi, int targetLen) {
        byte[] raw = bi.toByteArray();
        if (raw.length == targetLen) return raw;
        if (raw.length == targetLen + 1 && raw[0] == 0) {
            byte[] trimmed = new byte[targetLen];
            System.arraycopy(raw, 1, trimmed, 0, targetLen);
            return trimmed;
        }
        if (raw.length < targetLen) {
            byte[] padded = new byte[targetLen];
            System.arraycopy(raw, 0, padded, targetLen - raw.length, raw.length);
            return padded;
        }
        throw new IllegalArgumentException("BigInteger too large for " + targetLen + " bytes");
    }

    private static byte[] sha256(byte[] in) throws Exception {
        return MessageDigest.getInstance("SHA-256").digest(in);
    }

    private static String b64Url(byte[] in) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(in);
    }

    private static ByteArray userIdHandle(long userId) {
        return new ByteArray(ByteBuffer.allocate(Long.BYTES).putLong(userId).array());
    }

    private static ByteArray randomBytes(int n) {
        byte[] b = new byte[n];
        new java.security.SecureRandom().nextBytes(b);
        return new ByteArray(b);
    }
}
