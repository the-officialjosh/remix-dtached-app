package com.dtached.shared.util;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class CardSerialGeneratorTest {

    private static final String FORMAT_REGEX = "^[0-9A-HJKMNP-TV-Z]{4}-[0-9A-HJKMNP-TV-Z]{4}$";

    @Test
    void serialFor_isDeterministicForSameIdAndSecret() {
        CardSerialGenerator g1 = new CardSerialGenerator("super-secret-key-12345678");
        CardSerialGenerator g2 = new CardSerialGenerator("super-secret-key-12345678");

        assertThat(g1.serialFor(42L)).isEqualTo(g2.serialFor(42L));
    }

    @Test
    void serialFor_changesWhenSecretChanges() {
        CardSerialGenerator a = new CardSerialGenerator("secret-A-xxxxxxxxxxxxxxxxxxxx");
        CardSerialGenerator b = new CardSerialGenerator("secret-B-xxxxxxxxxxxxxxxxxxxx");

        assertThat(a.serialFor(42L)).isNotEqualTo(b.serialFor(42L));
    }

    @Test
    void serialFor_matchesDocumentedFormat() {
        CardSerialGenerator g = new CardSerialGenerator("some-secret-at-least-16-bytes");

        String serial = g.serialFor(1L);

        assertThat(serial).matches(FORMAT_REGEX);
    }

    @Test
    void serialFor_distinctIdsProduceDistinctSerials() {
        CardSerialGenerator g = new CardSerialGenerator("some-secret-at-least-16-bytes");

        Set<String> seen = new HashSet<>();
        for (long i = 1; i <= 1000; i++) {
            seen.add(g.serialFor(i));
        }
        // 32^8 = 1.1e12 possible serials; no collisions expected in 1000 ids.
        assertThat(seen).hasSize(1000);
    }

    @Test
    void serialFor_returnsNullForNullId() {
        CardSerialGenerator g = new CardSerialGenerator("some-secret-at-least-16-bytes");

        assertThat(g.serialFor(null)).isNull();
    }

    @Test
    void serialFor_worksWithBlankSecret_usingDevFallback() {
        CardSerialGenerator g = new CardSerialGenerator("");

        String s = g.serialFor(42L);

        assertThat(s).matches(FORMAT_REGEX);
    }
}
