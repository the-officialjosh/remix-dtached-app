package com.dtached.player.api.response;

import com.dtached.shared.api.dto.publicapi.PublicDtoFilter;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Static guard: the serialized JSON for {@link PublicPlayerResponse} must never
 * emit a key that matches {@link PublicDtoFilter#NEVER_PUBLIC_FIELDS}. Adding a
 * banned field to the DTO fails this test at build time, before a leak can
 * reach production.
 *
 * <p>The mapper here mirrors the global production configuration in
 * {@code JacksonConfig} (SNAKE_CASE property naming). A plain default mapper
 * would silently miss a leak like {@code private String parentEmail} because
 * it would emit {@code "parentEmail"} while the banned list stores
 * {@code "parent_email"}.
 */
class PublicPlayerResponseLeakTest {

    @Test
    void dtoDoesNotDeclareAnyNeverPublicField() throws Exception {
        // Fully-populated instance so Jackson emits every declared property in
        // the serialized JSON; any field name matching NEVER_PUBLIC_FIELDS would
        // surface as a key in the recursively collected key set below.
        PublicPlayerResponse.PublicPlayerTeam team = PublicPlayerResponse.PublicPlayerTeam.builder()
                .id(1L).slug("t").name("T").logoUrl("x").build();
        PublicPlayerResponse dto = PublicPlayerResponse.builder()
                .id(1L).scoutingSlug("s").firstName("F").lastName("L")
                .position("QB").teamPosition("QB").number(7)
                .photoUrl("p").videoUrl("v").bio("b").preferredDivision("A").schoolClub("c")
                .openToOffers(true)
                .dob("2010-01-01").city("Montréal").provinceState("QC").height("5'10").weight("150")
                .team(team).careerStats(java.util.List.of()).highlights(java.util.List.of())
                .build();

        ObjectMapper mapper = new ObjectMapper()
                .setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE);
        String json = mapper.writeValueAsString(dto);
        JsonNode root = mapper.readTree(json);
        Set<String> keys = new HashSet<>();
        collectFieldNames(root, keys);

        for (String banned : PublicDtoFilter.NEVER_PUBLIC_FIELDS) {
            assertThat(keys)
                    .as("PublicPlayerResponse serialized JSON leaks NEVER_PUBLIC_FIELDS entry '%s'", banned)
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
