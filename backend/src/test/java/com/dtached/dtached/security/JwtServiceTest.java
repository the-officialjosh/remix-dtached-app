package com.dtached.dtached.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    private JwtService jwtService;
    // Must be at least 256-bit (32 bytes) for HS256
    private static final String TEST_SECRET = "test-jwt-secret-key-must-be-at-least-32-chars-long-for-hmac";
    private static final long EXPIRATION_MS = 3600000; // 1 hour

    @BeforeEach
    void setUp() {
        jwtService = new JwtService(TEST_SECRET, EXPIRATION_MS, 604800000L);
    }

    // ─── Token Generation ───

    @Test
    void generateToken_shouldReturnNonNullToken() {
        String token = jwtService.generateToken("user@test.com", "PLAYER");

        assertNotNull(token);
        assertFalse(token.isBlank());
    }

    @Test
    void generateToken_shouldContainThreeParts() {
        String token = jwtService.generateToken("user@test.com", "ADMIN");

        // JWT format: header.payload.signature
        String[] parts = token.split("\\.");
        assertEquals(3, parts.length);
    }

    // ─── Email Extraction ───

    @Test
    void extractEmail_shouldReturnCorrectEmail() {
        String token = jwtService.generateToken("player@dtached.com", "PLAYER");

        assertEquals("player@dtached.com", jwtService.extractEmail(token));
    }

    @Test
    void extractEmail_shouldHandleSpecialCharacters() {
        String token = jwtService.generateToken("user+tag@test.co.uk", "COACH");

        assertEquals("user+tag@test.co.uk", jwtService.extractEmail(token));
    }

    // ─── Role Extraction ───

    @Test
    void extractRole_shouldReturnCorrectRole() {
        String token = jwtService.generateToken("admin@test.com", "ADMIN");

        assertEquals("ADMIN", jwtService.extractRole(token));
    }

    @Test
    void extractRole_shouldHandleAllRoles() {
        for (String role : new String[]{"ADMIN", "PLAYER", "COACH", "STAFF", "TEAM_MANAGER"}) {
            String token = jwtService.generateToken("user@test.com", role);
            assertEquals(role, jwtService.extractRole(token));
        }
    }

    @Test
    void extractRole_shouldHandleUnconfirmedRole() {
        String token = jwtService.generateToken("new@test.com", "UNCONFIRMED");

        assertEquals("UNCONFIRMED", jwtService.extractRole(token));
    }

    // ─── Token Validation ───

    @Test
    void isTokenValid_shouldReturnTrueForValidToken() {
        String token = jwtService.generateToken("user@test.com", "PLAYER");

        assertTrue(jwtService.isTokenValid(token));
    }

    @Test
    void isTokenValid_shouldReturnFalseForTamperedToken() {
        String token = jwtService.generateToken("user@test.com", "PLAYER");
        // Tamper with the token
        String tampered = token.substring(0, token.length() - 2) + "xx";

        assertFalse(jwtService.isTokenValid(tampered));
    }

    @Test
    void isTokenValid_shouldReturnFalseForGarbageToken() {
        assertFalse(jwtService.isTokenValid("totally.bogus.token"));
    }

    @Test
    void isTokenValid_shouldReturnFalseForEmptyString() {
        assertFalse(jwtService.isTokenValid(""));
    }

    @Test
    void isTokenValid_shouldReturnFalseForNull() {
        assertFalse(jwtService.isTokenValid(null));
    }

    @Test
    void isTokenValid_shouldReturnFalseForDifferentSecret() {
        String token = jwtService.generateToken("user@test.com", "PLAYER");

        // Create a different JwtService with a different secret
        JwtService otherService = new JwtService(
                "another-secret-key-at-least-32-characters-long-for-hmac-sha",
                EXPIRATION_MS,
                604800000L
        );

        assertFalse(otherService.isTokenValid(token));
    }

    // ─── Token Expiration ───

    @Test
    void isTokenValid_shouldReturnFalseForExpiredToken() {
        // Create service with 0ms expiration
        JwtService instantExpiry = new JwtService(TEST_SECRET, 0, 604800000L);
        String token = instantExpiry.generateToken("user@test.com", "PLAYER");

        // Token should be expired immediately
        assertFalse(instantExpiry.isTokenValid(token));
    }

    // ─── Round Trip ───

    @Test
    void roundTrip_shouldPreserveEmailAndRole() {
        String email = "admin@dtached.com";
        String role = "ADMIN";

        String token = jwtService.generateToken(email, role);

        assertEquals(email, jwtService.extractEmail(token));
        assertEquals(role, jwtService.extractRole(token));
        assertTrue(jwtService.isTokenValid(token));
    }

    @Test
    void differentUsers_shouldGetDifferentTokens() {
        String token1 = jwtService.generateToken("user1@test.com", "PLAYER");
        String token2 = jwtService.generateToken("user2@test.com", "PLAYER");

        assertNotEquals(token1, token2);
    }
}
