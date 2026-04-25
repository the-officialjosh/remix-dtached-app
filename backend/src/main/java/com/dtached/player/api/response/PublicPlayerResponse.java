package com.dtached.player.api.response;

import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * Privacy-filtered public projection of a {@link com.dtached.player.domain.entity.Player}.
 *
 * <p><b>Construction contract:</b> build <em>only</em> via
 * {@link com.dtached.player.application.service.PublicPlayerService}, which
 * routes every masked field through
 * {@link com.dtached.shared.api.dto.publicapi.PublicDtoFilter}. Never copy
 * a Player field directly into this DTO — the leak-test suite asserts none
 * of {@code PublicDtoFilter.NEVER_PUBLIC_FIELDS} are present in the
 * serialized JSON.
 */
@Data
@Builder
public class PublicPlayerResponse {
    private Long id;
    private String scoutingSlug;
    private String firstName;
    private String lastName;
    private String position;
    private String teamPosition;
    private Integer number;
    private String photoUrl;
    private String videoUrl;
    private String bio;
    private String preferredDivision;
    private String schoolClub;
    private Boolean openToOffers;
    private Boolean verified;

    // Privacy-gated fields — null when hidden by PlayerPrivacy defaults
    private String dob;
    private String city;
    private String provinceState;
    private String height;
    private String weight;

    private PublicPlayerTeam team;
    private List<PublicPlayerStat> careerStats;
    private List<PublicPlayerHighlight> highlights;

    @Data
    @Builder
    public static class PublicPlayerTeam {
        private Long id;
        private String slug;
        private String name;
        private String logoUrl;
    }

    @Data
    @Builder
    public static class PublicPlayerStat {
        private String label;
        private String value;
    }

    @Data
    @Builder
    public static class PublicPlayerHighlight {
        private Long id;
        private String url;
        private String caption;
    }
}
