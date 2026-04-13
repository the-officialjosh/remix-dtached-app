package com.dtached.dtached.dto;

import lombok.*;

import java.util.List;

@Data
@NoArgsConstructor @AllArgsConstructor
@Builder
public class EventGalleryDTO {
    private Long eventId;
    private String eventName;
    private String eventBannerUrl;
    private int mediaCount;
    private List<MediaDTO> photos;
}
