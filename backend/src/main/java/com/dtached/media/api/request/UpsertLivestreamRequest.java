package com.dtached.media.api.request;

import com.dtached.media.domain.entity.LivestreamProvider;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Payload for admin upsert of a {@link com.dtached.media.domain.entity.Livestream}.
 *
 * <p>Exactly one of {@code gameId} / {@code eventId} must be set — enforced by
 * {@code LivestreamService} (not by annotation — a cross-field @AssertTrue would
 * add noise without improving the error message).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpsertLivestreamRequest {

    @Positive
    private Long gameId;

    @Positive
    private Long eventId;

    @NotNull(message = "provider is required")
    private LivestreamProvider provider;

    @NotBlank(message = "url is required")
    @Size(max = 2048)
    private String url;

    @Size(max = 200)
    private String title;

    private LocalDateTime startsAt;

    private Boolean isLive;
}
