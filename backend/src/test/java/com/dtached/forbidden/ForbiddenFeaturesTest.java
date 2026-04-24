package com.dtached.forbidden;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Scope guardrail (master plan §10). Scans production source trees
 * ({@code backend/src/main}, {@code frontend/src}) for tokens that must
 * never appear in shipping code: betting / gambling vocabulary and the
 * AI auto-tag / auto-clip features that are explicitly out of scope for
 * the tournament platform.
 *
 * <p>Word boundaries prevent legitimate words like "offset" (contains
 * "bet") from matching. Any legitimate hit should be reworded at the
 * source rather than added to an allowlist — keeping this gate trivially
 * auditable.</p>
 */
class ForbiddenFeaturesTest {

    private static final Pattern FORBIDDEN = Pattern.compile(
            "\\b(bet|odds|gambling|sportsbook|casino|wager)\\b"
                    + "|\\bai\\s+auto-tag\\b"
                    + "|\\bai\\s+auto-clip\\b"
                    + "|\\bauto-clip\\b",
            Pattern.CASE_INSENSITIVE);

    private static final List<String> SCANNED_EXTENSIONS = List.of(
            ".java", ".kt", ".ts", ".tsx", ".js", ".jsx", ".mjs", ".cjs",
            ".html", ".css", ".scss", ".json", ".yaml", ".yml",
            ".properties", ".sql", ".md", ".txt", ".xml");

    private static final List<Path> ROOTS = List.of(
            Paths.get("src", "main"),
            Paths.get("..", "frontend", "src"));

    @Test
    void noForbiddenTokensInProductionSources() throws IOException {
        List<String> hits = new ArrayList<>();
        for (Path root : ROOTS) {
            if (!Files.exists(root)) {
                continue;
            }
            try (Stream<Path> stream = Files.walk(root)) {
                stream.filter(Files::isRegularFile)
                        .filter(ForbiddenFeaturesTest::isScannedExtension)
                        .forEach(p -> scanFile(p, hits));
            }
        }
        assertTrue(hits.isEmpty(),
                "Forbidden feature tokens found in production source ("
                        + hits.size() + " hit(s)):\n"
                        + String.join("\n", hits));
    }

    private static boolean isScannedExtension(Path path) {
        String name = path.getFileName().toString().toLowerCase();
        return SCANNED_EXTENSIONS.stream().anyMatch(name::endsWith);
    }

    private static void scanFile(Path path, List<String> hits) {
        try {
            List<String> lines = Files.readAllLines(path, StandardCharsets.UTF_8);
            for (int i = 0; i < lines.size(); i++) {
                Matcher m = FORBIDDEN.matcher(lines.get(i));
                if (m.find()) {
                    hits.add(path.normalize()
                            + ":" + (i + 1)
                            + " — matched '" + m.group()
                            + "' → " + lines.get(i).trim());
                }
            }
        } catch (IOException ignored) {
            // Skip unreadable / non-UTF8 files silently.
        }
    }
}
