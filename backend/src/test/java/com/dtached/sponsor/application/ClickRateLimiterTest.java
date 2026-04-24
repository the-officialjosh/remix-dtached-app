package com.dtached.sponsor.application;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ClickRateLimiter")
class ClickRateLimiterTest {

    /** Mutable clock that tests can advance by arbitrary durations. */
    private static final class AdvancingClock extends Clock {
        private final AtomicReference<Instant> now;

        AdvancingClock(Instant start) {
            this.now = new AtomicReference<>(start);
        }

        void advance(Duration d) {
            now.updateAndGet(cur -> cur.plus(d));
        }

        @Override public Instant instant() { return now.get(); }
        @Override public java.time.ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(java.time.ZoneId zone) { return this; }
    }

    private ClickRateLimiter limiter(AdvancingClock clock) {
        return new ClickRateLimiter(clock, Duration.ofSeconds(60));
    }

    @Test
    @DisplayName("first click for an (ip, placement) pair always counts")
    void firstClickCounts() {
        AdvancingClock clock = new AdvancingClock(Instant.parse("2026-01-01T00:00:00Z"));
        ClickRateLimiter rl = limiter(clock);

        assertThat(rl.shouldCount("1.2.3.4", 10L)).isTrue();
    }

    @Test
    @DisplayName("second click inside the window does not count")
    void secondClickInsideWindowDoesNotCount() {
        AdvancingClock clock = new AdvancingClock(Instant.parse("2026-01-01T00:00:00Z"));
        ClickRateLimiter rl = limiter(clock);

        assertThat(rl.shouldCount("1.2.3.4", 10L)).isTrue();
        clock.advance(Duration.ofSeconds(30));
        assertThat(rl.shouldCount("1.2.3.4", 10L)).isFalse();
    }

    @Test
    @DisplayName("click after the window elapses counts again")
    void clickAfterWindowCounts() {
        AdvancingClock clock = new AdvancingClock(Instant.parse("2026-01-01T00:00:00Z"));
        ClickRateLimiter rl = limiter(clock);

        assertThat(rl.shouldCount("1.2.3.4", 10L)).isTrue();
        clock.advance(Duration.ofSeconds(61));
        assertThat(rl.shouldCount("1.2.3.4", 10L)).isTrue();
    }

    @Test
    @DisplayName("different IPs are independent")
    void differentIpsIndependent() {
        AdvancingClock clock = new AdvancingClock(Instant.parse("2026-01-01T00:00:00Z"));
        ClickRateLimiter rl = limiter(clock);

        assertThat(rl.shouldCount("1.1.1.1", 10L)).isTrue();
        assertThat(rl.shouldCount("2.2.2.2", 10L)).isTrue();
    }

    @Test
    @DisplayName("different placements are independent")
    void differentPlacementsIndependent() {
        AdvancingClock clock = new AdvancingClock(Instant.parse("2026-01-01T00:00:00Z"));
        ClickRateLimiter rl = limiter(clock);

        assertThat(rl.shouldCount("1.1.1.1", 10L)).isTrue();
        assertThat(rl.shouldCount("1.1.1.1", 11L)).isTrue();
    }
}
