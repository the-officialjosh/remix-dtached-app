package com.dtached.media.application.service;

import com.dtached.media.domain.entity.LivestreamProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LivestreamUrlValidatorTest {

    private final LivestreamUrlValidator validator = new LivestreamUrlValidator();

    @ParameterizedTest
    @ValueSource(strings = {
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            "https://youtu.be/dQw4w9WgXcQ",
            "https://www.youtube.com/live/dQw4w9WgXcQ",
            "https://youtube.com/embed/dQw4w9WgXcQ",
            "http://youtube.com/watch?v=dQw4w9WgXcQ"
    })
    void youtube_accepts(String url) {
        assertThatCode(() -> validator.validate(LivestreamProvider.YOUTUBE, url))
                .doesNotThrowAnyException();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "https://vimeo.com/dQw4w9WgXcQ",
            "https://twitch.tv/foo",
            "https://www.youtube.com/watch?v=short",
            "not a url",
            "https://youtube.com/"
    })
    void youtube_rejects(String url) {
        assertThatThrownBy(() -> validator.validate(LivestreamProvider.YOUTUBE, url))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "https://twitch.tv/dtached",
            "https://www.twitch.tv/dtached",
            "https://twitch.tv/videos/123456789"
    })
    void twitch_accepts(String url) {
        assertThatCode(() -> validator.validate(LivestreamProvider.TWITCH, url))
                .doesNotThrowAnyException();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "https://twitch.tv/ab",
            "https://twitch.tv/videos/abc",
            "https://youtube.com/watch?v=dQw4w9WgXcQ"
    })
    void twitch_rejects(String url) {
        assertThatThrownBy(() -> validator.validate(LivestreamProvider.TWITCH, url))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "https://vimeo.com/1234567",
            "https://www.vimeo.com/123456789",
            "https://vimeo.com/123456789/abc123"
    })
    void vimeo_accepts(String url) {
        assertThatCode(() -> validator.validate(LivestreamProvider.VIMEO, url))
                .doesNotThrowAnyException();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "https://vimeo.com/123",
            "https://vimeo.com/abcdefg",
            "https://youtube.com/watch?v=dQw4w9WgXcQ"
    })
    void vimeo_rejects(String url) {
        assertThatThrownBy(() -> validator.validate(LivestreamProvider.VIMEO, url))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "https://stream.example.com/live/feed.m3u8",
            "https://cdn.provider.tv/event/42"
    })
    void custom_acceptsHttpsWithHost(String url) {
        assertThatCode(() -> validator.validate(LivestreamProvider.CUSTOM, url))
                .doesNotThrowAnyException();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "http://insecure.example.com/live",
            "ftp://example.com/stream",
            "javascript:alert(1)",
            "https://nodot"
    })
    void custom_rejectsInsecureOrMalformed(String url) {
        assertThatThrownBy(() -> validator.validate(LivestreamProvider.CUSTOM, url))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsNullOrBlank() {
        assertThatThrownBy(() -> validator.validate(LivestreamProvider.YOUTUBE, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> validator.validate(LivestreamProvider.YOUTUBE, "   "))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsNullProvider() {
        assertThatThrownBy(() -> validator.validate(null, "https://youtube.com/watch?v=dQw4w9WgXcQ"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
