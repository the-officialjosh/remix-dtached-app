package com.dtached.auth.application.facade.validator;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.interfaces.DecodedJWT;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.time.Instant;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

class AppleClientSecretGeneratorTest {

    private static final String TEAM_ID   = "TEAMID1234";
    private static final String KEY_ID    = "KEYID1234AB";
    private static final String CLIENT_ID = "com.example.app";

    private static ECPublicKey  testPublicKey;
    private static String       testPrivateKeyPem;   // real newlines
    private static String       testPrivateKeyPemEscaped; // literal \n (Railway style)

    @BeforeAll
    static void generateKeyPair() throws Exception {
        KeyPairGenerator kpg = KeyPairGenerator.getInstance("EC");
        kpg.initialize(new ECGenParameterSpec("secp256r1"));
        KeyPair kp = kpg.generateKeyPair();

        testPublicKey = (ECPublicKey) kp.getPublic();
        ECPrivateKey priv = (ECPrivateKey) kp.getPrivate();

        String b64 = Base64.getMimeEncoder(64, new byte[]{'\n'})
                .encodeToString(priv.getEncoded());
        testPrivateKeyPem = "-----BEGIN PRIVATE KEY-----\n" + b64 + "\n-----END PRIVATE KEY-----";

        // Railway-style: literal \n characters instead of real newlines
        testPrivateKeyPemEscaped = testPrivateKeyPem.replace("\n", "\\n");
    }

    // ─── helpers ────────────────────────────────────────────────────────────

    private AppleClientSecretGenerator build() {
        return build(testPrivateKeyPem);
    }

    private AppleClientSecretGenerator build(String pemValue) {
        AppleClientSecretGenerator gen = new AppleClientSecretGenerator(TEAM_ID, KEY_ID, CLIENT_ID, pemValue);
        gen.init(); // replicate @PostConstruct — no Spring context in unit tests
        return gen;
    }

    // ─── tests ──────────────────────────────────────────────────────────────

    @Test
    void generate_producesVerifiableJwt() {
        String token = build().generate();
        assertDoesNotThrow(() ->
                JWT.require(Algorithm.ECDSA256(testPublicKey, null))
                        .build()
                        .verify(token)
        );
    }

    @Test
    void generate_claimsAreCorrect() {
        Instant before = Instant.now().minusSeconds(1);
        String token = build().generate();
        Instant after = Instant.now().plusSeconds(1);

        DecodedJWT jwt = JWT.decode(token);

        assertEquals(TEAM_ID,                       jwt.getIssuer());
        assertEquals(CLIENT_ID,                     jwt.getSubject());
        assertEquals("https://appleid.apple.com",   jwt.getAudience().get(0));
        assertTrue(jwt.getIssuedAtAsInstant().isAfter(before), "iat should be >= now-1s");
        assertTrue(jwt.getIssuedAtAsInstant().isBefore(after), "iat should be <= now+1s");

        Instant expectedExp = jwt.getIssuedAtAsInstant().plusSeconds(300);
        assertEquals(expectedExp, jwt.getExpiresAtAsInstant());
    }

    @Test
    void generate_headerHasCorrectKidAndAlg() {
        String token = build().generate();
        DecodedJWT jwt = JWT.decode(token);

        assertEquals(KEY_ID,  jwt.getKeyId());
        assertEquals("ES256", jwt.getAlgorithm());
    }

    @Test
    void generate_secondCallReturnsSameTokenWithinCacheWindow() {
        AppleClientSecretGenerator gen = build();
        String first  = gen.generate();
        String second = gen.generate();
        assertSame(first, second, "Should return the identical cached String object");
    }

    @Test
    void generate_afterCacheInvalidation_returnsNewToken() throws Exception {
        AppleClientSecretGenerator gen = build();
        String first = gen.generate();

        // Invalidate cache via package-private seam
        gen.clearCachedHolder();

        // Small sleep so iat must differ (JWT timestamps are in whole seconds)
        Thread.sleep(1_100);
        String second = gen.generate();

        assertNotEquals(first, second, "Should generate a fresh token after cache cleared");
    }

    @Test
    void generate_literalBackslashNPemParsesCorrectly() {
        AppleClientSecretGenerator gen = build(testPrivateKeyPemEscaped);
        // If Railway-style PEM parses properly, the token verifies successfully
        String token = gen.generate();
        assertDoesNotThrow(() ->
                JWT.require(Algorithm.ECDSA256(testPublicKey, null))
                        .build()
                        .verify(token)
        );
    }

    @Test
    void generate_blankTeamId_throwsIllegalState() {
        AppleClientSecretGenerator gen = new AppleClientSecretGenerator("", KEY_ID, CLIENT_ID, testPrivateKeyPem);
        gen.init(); // blank team-id → configured=false; no exception during init
        IllegalStateException ex = assertThrows(IllegalStateException.class, gen::generate);
        assertEquals("Apple OAuth not configured", ex.getMessage());
    }
}
