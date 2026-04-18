package com.dtached.player.api.response;

import lombok.*;

@Data
@NoArgsConstructor @AllArgsConstructor
@Builder
public class PlayerDTO {
    private Long id;
    private String name;
    private String teamName;
    private Integer number;
    private String position;
    private String teamPosition;
    private String photo;
    private String height;
    private String weight;
    private String city;
    private String provinceState;
    private String instagram;
    private String dob;
    private String gender;
    private String linkedUserId;
    private Integer isVerified;
    private String pendingTeamName;
    private String pendingCategory;
    private Integer jerseyConfirmed;
    private String playerTag;
    private String playerPhotoUrl;
    private String videoUrl;
    private String divisionName;
    private String waiverStatus;
    private Boolean freeAgentVisible;
    private Integer activeCardTier;
    private Integer maxUnlockedCardTier;
}
