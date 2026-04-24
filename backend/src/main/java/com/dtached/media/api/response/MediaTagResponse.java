package com.dtached.media.api.response;

import com.dtached.media.domain.entity.MediaTagEntityType;
import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MediaTagResponse {
    private Long id;
    private Long mediaId;
    private MediaTagEntityType entityType;
    private Long entityId;
    private LocalDateTime createdAt;
}
