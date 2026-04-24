package com.dtached.event.recap.api.response;

import com.dtached.event.recap.domain.entity.EventRecap;
import com.dtached.event.recap.domain.entity.RecapStatus;
import lombok.Builder;
import lombok.Value;

import java.time.LocalDateTime;

@Value
@Builder
public class EventRecapResponse {
    Long id;
    Long eventId;
    String title;
    String bodyMarkdown;
    RecapStatus status;
    LocalDateTime publishedAt;
    LocalDateTime updatedAt;

    public static EventRecapResponse from(EventRecap r) {
        return EventRecapResponse.builder()
                .id(r.getId())
                .eventId(r.getEvent() == null ? null : r.getEvent().getId())
                .title(r.getTitle())
                .bodyMarkdown(r.getBodyMarkdown())
                .status(r.getStatus())
                .publishedAt(r.getPublishedAt())
                .updatedAt(r.getUpdatedAt())
                .build();
    }
}
