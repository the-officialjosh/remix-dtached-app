package com.dtached.sponsor.application;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * In-memory, thread-safe rate limiter for sponsor-placement click counting.
 * Intentionally simple: one counted click per (IP, placementId) key per
 * 60-second window. This is NOT a security filter — it exists so rapid
 * repeat-clicks from the same viewer (double-taps, browser retries) do not
 * inflate the counter. The redirect itself still happens every time.
 *
 * <p>Cleanup is lazy and probabilistic to avoid pulling in
 * {@code @EnableScheduling} just for a best-effort maintenance sweep: roughly
 * 1-in-100 {@link #shouldCount} calls evicts entries older than twice the
 * window. Under normal load this keeps the map bounded; under pathological
 * load the map still grows sub-linearly in unique (IP, placement) pairs.
 *
 * <p>The production bean uses {@link Clock#systemUTC()}. Tests construct the
 * limiter directly with a mutable {@link Clock} so they can advance time.
 */
@Component
public class ClickRateLimiter {

    private static final Duration WINDOW = Duration.ofSeconds(60);
    private static final Duration CLEANUP_AGE = WINDOW.multipliedBy(2);
    /** Probability (1 in N) that a {@link #shouldCount} call also sweeps. */
    private static final int CLEANUP_PROBABILITY = 100;

    private final Clock clock;
    private final Duration window;
    private final Map<String, Instant> lastClick = new ConcurrentHashMap<>();

    /** Spring-injected default. */
    public ClickRateLimiter() {
        this(Clock.systemUTC(), WINDOW);
    }

    /** Package-private for tests — lets tests supply a mutable clock + shrunken window. */
    ClickRateLimiter(Clock clock, Duration window) {
        this.clock = clock;
        this.window = window;
    }

    /**
     * Atomically decide whether a click for {@code (ip, placementId)} should
     * count toward the DB counter. Returns {@code true} iff no prior entry
     * exists OR the prior entry is older than the configured window.
     * Updates the map in either case — counted clicks and
     * within-window repeat clicks both refresh the entry timestamp.
     * Actually: only counted clicks refresh the timestamp. Repeat clicks
     * inside the window leave the existing timestamp alone so a sustained
     * burst doesn't indefinitely starve the counter.
     */
    public boolean shouldCount(String ip, Long placementId) {
        maybeCleanup();
        String key = ip + ":" + placementId;
        Instant now = clock.instant();
        Instant[] outcome = new Instant[1];
        lastClick.compute(key, (k, existing) -> {
            if (existing == null || Duration.between(existing, now).compareTo(window) >= 0) {
                outcome[0] = now;
                return now;
            }
            outcome[0] = existing;
            return existing;
        });
        return outcome[0] == now;
    }

    private void maybeCleanup() {
        if (lastClick.isEmpty()) {
            return;
        }
        if (ThreadLocalRandom.current().nextInt(CLEANUP_PROBABILITY) != 0) {
            return;
        }
        Instant threshold = clock.instant().minus(CLEANUP_AGE);
        Iterator<Map.Entry<String, Instant>> it = lastClick.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, Instant> entry = it.next();
            if (entry.getValue().isBefore(threshold)) {
                it.remove();
            }
        }
    }
}
