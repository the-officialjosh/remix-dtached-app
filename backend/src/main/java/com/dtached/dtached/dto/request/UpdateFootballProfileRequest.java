package com.dtached.dtached.dto.request;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdateFootballProfileRequest {

    private String bio;
    private String position;
    private String number;
    private String height;
    private String weight;
    private String jerseySize;
    private String shortsSize;
    private String schoolClub;
    private String videoUrl;
    private String openToOffers;
}
