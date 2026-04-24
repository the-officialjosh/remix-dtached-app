package com.dtached.media.api.response;

import com.dtached.media.domain.entity.LivestreamProvider;
import com.dtached.media.domain.entity.LivestreamStatus;
import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LivestreamResponse {
    private Long id;
    private Long gameId;
    private Long eventId;
    private LivestreamProvider provider;
    private String url;
    private String title;
    private LocalDateTime startsAt;
    private Boolean isLive;
    private LivestreamStatus status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
