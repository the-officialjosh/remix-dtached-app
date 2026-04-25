package com.dtached.event.api.response;

import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * Read-only public projection of a {@code TournamentEvent} for
 * {@code GET /api/public/events/{slug}}. Safe subset: omits back-office
 * fields (requiredFields, maxTeams, createdAt) and carries the four tab
 * payloads the Wave-2 D.1 page renders.
 */
@Data
@Builder
public class PublicEventResponse {
    private Long id;
    private String slug;
    private String name;
    private String nameFr;
    private String description;
    private String descriptionFr;
    private String location;
    private String city;
    private String provinceState;
    private String startDate;
    private String endDate;
    private String format;
    private String status;
    private String eventType;
    private String bannerUrl;

    private List<PublicGame> schedule;
    private List<PublicStanding> standings;
    private List<PublicTeamSummary> teams;
    private List<PublicMedia> media;

    @Data
    @Builder
    public static class PublicGame {
        private Long id;
        private String homeTeamName;
        private String awayTeamName;
        private Integer homeScore;
        private Integer awayScore;
        private String status;
        private String kickoffAt;
        private String fieldName;
    }

    @Data
    @Builder
    public static class PublicStanding {
        private String teamName;
        private String teamSlug;
        private Integer gp;
        private Integer wins;
        private Integer losses;
        private Integer ties;
        private Integer pts;
        private Integer pf;
        private Integer pa;
        private Integer pd;
    }

    @Data
    @Builder
    public static class PublicTeamSummary {
        private Long id;
        private String slug;
        private String name;
        private String logoUrl;
        private String city;
    }

    @Data
    @Builder
    public static class PublicMedia {
        private Long id;
        private String url;
        private String caption;
        private String mediaType;
    }
}
