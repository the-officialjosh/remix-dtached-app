package com.dtached.media.application.service;

import com.dtached.media.domain.entity.LivestreamProvider;
import org.springframework.stereotype.Component;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Validates livestream URLs against the declared {@link LivestreamProvider}
 * so bad embeds never reach the player (issue #802).
 *
 * <p>Patterns accept the canonical public URL shapes for each provider.
 * Anything that does not match is rejected with an {@link IllegalArgumentException}
 * — the caller returns 400 instead of storing a broken embed.</p>
 */
@Component
public class LivestreamUrlValidator {

    private static final Pattern YOUTUBE = Pattern.compile(
            "^https?://(?:www\\.)?(?:youtube\\.com/(?:watch\\?v=|live/|embed/)|youtu\\.be/)"
                    + "([a-zA-Z0-9_-]{11})(?:[?&].*)?$");

    private static final Pattern TWITCH_CHANNEL = Pattern.compile(
            "^https?://(?:www\\.)?twitch\\.tv/([a-zA-Z0-9_]{3,25})/?$");

    private static final Pattern TWITCH_VIDEO = Pattern.compile(
            "^https?://(?:www\\.)?twitch\\.tv/videos/(\\d+)/?$");

    private static final Pattern VIMEO = Pattern.compile(
            "^https?://(?:www\\.)?vimeo\\.com/(\\d{7,})(?:/[a-zA-Z0-9]+)?/?$");

    private static final Pattern CUSTOM_HTTPS = Pattern.compile(
            "^https://[^\\s]+\\.[^\\s]+$");

    public void validate(LivestreamProvider provider, String url) {
        if (provider == null) {
            throw new IllegalArgumentException("provider is required");
        }
        if (url == null || url.isBlank()) {
            throw new IllegalArgumentException("url is required");
        }
        String trimmed = url.trim();
        switch (provider) {
            case YOUTUBE -> require(YOUTUBE.matcher(trimmed), provider, trimmed);
            case TWITCH -> {
                Matcher channel = TWITCH_CHANNEL.matcher(trimmed);
                Matcher video = TWITCH_VIDEO.matcher(trimmed);
                if (!channel.matches() && !video.matches()) {
                    throw invalid(provider, trimmed);
                }
            }
            case VIMEO -> require(VIMEO.matcher(trimmed), provider, trimmed);
            case CUSTOM -> require(CUSTOM_HTTPS.matcher(trimmed), provider, trimmed);
        }
    }

    private static void require(Matcher m, LivestreamProvider p, String url) {
        if (!m.matches()) {
            throw invalid(p, url);
        }
    }

    private static IllegalArgumentException invalid(LivestreamProvider p, String url) {
        return new IllegalArgumentException(
                "Invalid " + p.name() + " URL: " + url);
    }
}
