package com.dtached.team.api.response;

import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * Read-only public projection of a {@code Team} for
 * {@code GET /api/public/teams/{slug}}. Deliberately narrow: roster entries
 * expose only name/position/number/photo/scoutingSlug — no PII-adjacent
 * fields (dob, city, height, weight, email, phone, parent_*, emergency_*).
 * Those are owned by {@code PublicPlayerService}'s privacy-aware projection.
 */
@Data
@Builder
public class PublicTeamResponse {
    private Long id;
    private String slug;
    private String name;
    private String city;
    private String provinceState;
    private String logoUrl;
    private String bannerUrl;
    private String primaryColor;
    private String secondaryColor;
    private String bio;
    private Integer gp;
    private Integer wins;
    private Integer losses;
    private Integer ties;
    private Integer pts;
    private Integer pf;
    private Integer pa;
    private Integer pd;

    private List<PublicRosterEntry> roster;
    private List<PublicTeamGame> upcomingGames;
    private List<PublicTeamGame> pastGames;
    private List<PublicTeamMedia> media;

    @Data
    @Builder
    public static class PublicRosterEntry {
        private String scoutingSlug;
        private String firstName;
        private String lastName;
        private String position;
        private Integer number;
        private String photoUrl;
        /** {@code true} when the player's identity has been verified by admins. */
        private Boolean verified;
    }

    @Data
    @Builder
    public static class PublicTeamGame {
        private Long id;
        private String opponentName;
        /** URL slug for the opponent team — used to build the /teams/{slug} link. */
        private String opponentSlug;
        private String status;
        private String kickoffAt;
        private Integer ownScore;
        private Integer opponentScore;
        /** Field or venue name for the fixture, e.g. "Field 1" or "Parc Jean-Drapeau". */
        private String location;
    }

    @Data
    @Builder
    public static class PublicTeamMedia {
        private Long id;
        private String url;
        private String caption;
    }
}
