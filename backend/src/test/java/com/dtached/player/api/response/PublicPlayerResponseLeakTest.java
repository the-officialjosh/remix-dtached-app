package com.dtached.player.api.response;

import com.dtached.shared.api.dto.publicapi.PublicDtoFilter;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Static guard: the declared field names of {@link PublicPlayerResponse} must
 * never overlap with {@link PublicDtoFilter#NEVER_PUBLIC_FIELDS}. Adding a
 * banned field to the DTO fails this test at build time, before a leak can
 * reach production.
 */
class PublicPlayerResponseLeakTest {

    @Test
    void dtoDoesNotDeclareAnyNeverPublicField() throws Exception {
        // Fully-populated instance so Jackson emits every declared property in
        // the serialized JSON; any field name matching NEVER_PUBLIC_FIELDS would
        // surface as a quoted key here and fail the contains-check below.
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

        String json = new ObjectMapper().writeValueAsString(dto);

        for (String field : PublicDtoFilter.NEVER_PUBLIC_FIELDS) {
            assertThat(json)
                    .as("PublicPlayerResponse JSON leaks NEVER_PUBLIC_FIELDS entry '%s'", field)
                    .doesNotContain("\"" + field + "\"");
        }
    }
}
