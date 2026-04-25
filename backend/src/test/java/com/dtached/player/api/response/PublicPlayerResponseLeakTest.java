package com.dtached.player.api.response;

import com.dtached.shared.api.dto.publicapi.PublicDtoFilter;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Static guard: the serialized JSON for {@link PublicPlayerResponse} must never
 * emit a key that matches {@link PublicDtoFilter#NEVER_PUBLIC_FIELDS} at any
 * nesting depth — including inside the {@code team}, {@code careerStats}, and
 * {@code highlights} sub-objects.
 *
 * <p>The mapper mirrors the global production configuration in
 * {@code JacksonConfig} (SNAKE_CASE property naming). A plain default mapper
 * would silently miss a leak like {@code private String parentEmail} because
 * it would emit {@code "parentEmail"} while the banned list stores
 * {@code "parent_email"}.
 *
 * <p>D.10 / #785 extends the original D.3 test to also cover a fully-populated
 * {@code careerStats} list and asserts no banned key leaks from any nested
 * object at every depth.
 */
class PublicPlayerResponseLeakTest {

    private static final ObjectMapper MAPPER = new ObjectMapper()
            .setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE);

    /**
     * Base variant (D.3): empty stats and highlights lists — verifies that the
     * top-level and team sub-object contain none of NEVER_PUBLIC_FIELDS.
     */
    @Test
    void dtoDoesNotDeclareAnyNeverPublicField() throws Exception {
        PublicPlayerResponse dto = fullDto(List.of(), List.of());
        assertNoLeaks(dto);
    }

    /**
     * D.10 extension: populated {@code careerStats} list — each
     * {@link PublicPlayerResponse.PublicPlayerStat} entry must not introduce a
     * banned key anywhere in the serialized tree.
     */
    @Test
    void populatedCareerStatsDontLeakAnyNeverPublicField() throws Exception {
        List<PublicPlayerResponse.PublicPlayerStat> stats = List.of(
                PublicPlayerResponse.PublicPlayerStat.builder().label("GP").value("12").build(),
                PublicPlayerResponse.PublicPlayerStat.builder().label("Touchdowns").value("8").build(),
                PublicPlayerResponse.PublicPlayerStat.builder().label("Interceptions").value("3").build()
        );
        PublicPlayerResponse dto = fullDto(stats, List.of());
        assertNoLeaks(dto);
    }

    /**
     * D.10 extension: populated {@code highlights} list — ensures no banned
     * key appears in the nested highlight objects.
     */
    @Test
    void populatedHighlightsDontLeakAnyNeverPublicField() throws Exception {
        List<PublicPlayerResponse.PublicPlayerHighlight> highlights = List.of(
                PublicPlayerResponse.PublicPlayerHighlight.builder()
                        .id(1L).url("https://example.com/clip1").caption("Great play").build()
        );
        PublicPlayerResponse dto = fullDto(List.of(), highlights);
        assertNoLeaks(dto);
    }

    // ── helpers ──────────────────────────────────────────────────────────────

    private static PublicPlayerResponse fullDto(
            List<PublicPlayerResponse.PublicPlayerStat> stats,
            List<PublicPlayerResponse.PublicPlayerHighlight> highlights) {

        PublicPlayerResponse.PublicPlayerTeam team = PublicPlayerResponse.PublicPlayerTeam.builder()
                .id(1L).slug("t").name("T").logoUrl("x").build();
        return PublicPlayerResponse.builder()
                .id(1L).scoutingSlug("s").firstName("F").lastName("L")
                .position("QB").teamPosition("QB").number(7)
                .photoUrl("p").videoUrl("v").bio("b").preferredDivision("A").schoolClub("c")
                .openToOffers(true).verified(true)
                .dob("2010-01-01").city("Montréal").provinceState("QC")
                .height("5'10").weight("150")
                .team(team)
                .careerStats(stats)
                .highlights(highlights)
                .build();
    }

    private static void assertNoLeaks(PublicPlayerResponse dto) throws Exception {
        String json = MAPPER.writeValueAsString(dto);
        JsonNode root = MAPPER.readTree(json);
        Set<String> keys = new HashSet<>();
        collectFieldNames(root, keys);

        for (String banned : PublicDtoFilter.NEVER_PUBLIC_FIELDS) {
            assertThat(keys)
                    .as("PublicPlayerResponse JSON (at any depth) leaks NEVER_PUBLIC_FIELDS entry '%s'", banned)
                    .doesNotContain(banned);
        }
    }

    private static void collectFieldNames(JsonNode node, Set<String> acc) {
        if (node.isObject()) {
            node.fields().forEachRemaining(e -> {
                acc.add(e.getKey());
                collectFieldNames(e.getValue(), acc);
            });
        } else if (node.isArray()) {
            node.forEach(child -> collectFieldNames(child, acc));
        }
    }
}
