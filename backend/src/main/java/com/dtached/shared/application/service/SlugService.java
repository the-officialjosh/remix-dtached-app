package com.dtached.shared.application.service;

import org.springframework.stereotype.Service;

import java.text.Normalizer;

/**
 * Java-side slug generator that mirrors the {@code dtached_slugify} PL/pgSQL
 * function added in V83. Used by services that need to produce a slug at
 * runtime (e.g. new events/teams/players created post-launch) without a
 * round-trip to the database. Plan F.9 — issue #784.
 *
 * <p>Parity rules with the SQL function — lower-case, NFD-strip accents,
 * replace non {@code [a-z0-9]} with a single dash, collapse runs, trim edges,
 * fall back to {@code "entry"} for empty input, cap at 100 chars. Any
 * divergence risks a URL that the DB's unique index would reject, so the
 * unit tests in {@code SlugServiceTest} lock the behaviour down.
 *
 * <p>{@link #slugifyWithId} appends the row id with a dash — matches the V83
 * backfill pattern so share links generated from memory are stable against
 * the backfilled database state.
 */
@Service
public class SlugService {

    private static final String FALLBACK = "entry";
    private static final int MAX_BASE_LENGTH = 100;

    /** Produce a URL-safe slug from free-form text. */
    public String slugify(String input) {
        if (input == null) return FALLBACK;
        String trimmed = input.trim();
        if (trimmed.isEmpty()) return FALLBACK;

        String normalized = Normalizer.normalize(trimmed, Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
        String lower = normalized.toLowerCase(java.util.Locale.ROOT);
        String dashed = lower.replaceAll("[^a-z0-9]+", "-");
        String trimmedDashes = dashed.replaceAll("(^-+|-+$)", "");
        if (trimmedDashes.isEmpty()) return FALLBACK;
        return trimmedDashes.length() > MAX_BASE_LENGTH
                ? trimmedDashes.substring(0, MAX_BASE_LENGTH)
                : trimmedDashes;
    }

    /**
     * Produce a deterministic slug suffixed with the row id — same shape the
     * V83 backfill used ({@code slug || '-' || id}). Prefer this over
     * {@link #slugify(String)} when writing to a unique-slug column.
     */
    public String slugifyWithId(String input, Long id) {
        if (id == null) throw new IllegalArgumentException("id must not be null for slugifyWithId");
        return slugify(input) + "-" + id;
    }
}
