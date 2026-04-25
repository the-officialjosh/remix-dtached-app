package com.dtached.media.api.response;

import lombok.Builder;
import lombok.Value;

import java.util.List;

/**
 * Paged container for public media galleries. Mirrors Spring {@code Page}
 * shape without leaking internal {@code Sort}/{@code Pageable} details.
 */
@Value
@Builder
public class PublicMediaPageResponse {
    List<PublicMediaCardResponse> content;
    int page;
    int size;
    long totalElements;
    int totalPages;
}
