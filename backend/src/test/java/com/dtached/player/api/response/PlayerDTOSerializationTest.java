package com.dtached.player.api.response;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Jackson serialization contract for {@link PlayerDTO}.
 *
 * <p>W3b (#688) introduces a canonical {@code photoUrl} field on
 * {@link PlayerDTO}. These tests pin the JSON contract that the frontend
 * relies on:
 * <ul>
 *   <li>Canonical {@code photoUrl} is present and correct.</li>
 *   <li>Legacy {@code photo} / {@code playerPhotoUrl} are still emitted
 *       with the same value, so in-flight frontend readers don't break
 *       during the expand window.</li>
 *   <li>Every emitted key is camelCase — no snake_case keys leak into
 *       the response (e.g. {@code membership_status}, {@code photo_url})
 *       via field rename / annotation drift.</li>
 * </ul>
 *
 * <p>Plain {@link ObjectMapper} with no overrides — this mirrors how the
 * Spring Jackson converter will serialize the DTO in production for
 * anyone who hasn't globally reconfigured the mapper (we don't).
 */
class PlayerDTOSerializationTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    private PlayerDTO buildDTO() {
        return PlayerDTO.builder()
                .id(42L)
                .name("Jane Doe")
                .firstName("Jane")
                .lastName("Doe")
                .teamName("Wolves")
                .number(7)
                .position("QB")
                .photo("https://cdn.example.com/jane.png")
                .photoUrl("https://cdn.example.com/jane.png")
                .playerPhotoUrl("https://cdn.example.com/jane.png")
                .jerseyConfirmed(1)
                .isVerified(1)
                .totalGames(0)
                .build();
    }

    @Test
    void serializes_canonicalPhotoUrlField() throws Exception {
        Map<String, Object> json = roundTrip(buildDTO());

        assertTrue(json.containsKey("photoUrl"),
                "PlayerDTO JSON must expose the canonical `photoUrl` field");
        assertEquals("https://cdn.example.com/jane.png", json.get("photoUrl"));
    }

    @Test
    void serializes_legacyPhotoAndPlayerPhotoUrlWithSameValue() throws Exception {
        // Expand-window back-compat: both deprecated fields must carry the
        // same value as the canonical one until the contract migration
        // lands.
        Map<String, Object> json = roundTrip(buildDTO());

        assertEquals("https://cdn.example.com/jane.png", json.get("photo"));
        assertEquals("https://cdn.example.com/jane.png", json.get("playerPhotoUrl"));
    }

    @Test
    void serializes_onlyCamelCaseKeys_noSnakeCaseDrift() throws Exception {
        Map<String, Object> json = roundTrip(buildDTO());

        for (String key : json.keySet()) {
            assertFalse(key.contains("_"),
                    "PlayerDTO must emit camelCase only; found snake_case key: " + key);
        }

        // Belt-and-braces pins for specific fields we never want to see
        // leak into JSON during this refactor.
        assertFalse(json.containsKey("photo_url"),
                "`photo_url` (snake_case) must NOT appear in JSON — use `photoUrl`");
        assertFalse(json.containsKey("player_photo_url"),
                "`player_photo_url` must NOT appear in JSON — use `playerPhotoUrl` / `photoUrl`");
        assertFalse(json.containsKey("membership_status"),
                "`membership_status` must NOT leak onto PlayerDTO");
        assertFalse(json.containsKey("registration_status"),
                "`registration_status` must NOT leak onto PlayerDTO");
    }

    @Test
    void serializes_nullPhotoUrl_asJsonNull() throws Exception {
        PlayerDTO dto = PlayerDTO.builder()
                .id(1L)
                .name("Test User")
                .firstName("Test")
                .lastName("User")
                .build();

        Map<String, Object> json = roundTrip(dto);

        assertTrue(json.containsKey("photoUrl"),
                "photoUrl key must always be present, even when null");
        assertNull(json.get("photoUrl"));
    }

    // --- helpers ---------------------------------------------------------

    private Map<String, Object> roundTrip(PlayerDTO dto) throws Exception {
        String json = objectMapper.writeValueAsString(dto);
        return objectMapper.readValue(json, new TypeReference<>() {});
    }
}
