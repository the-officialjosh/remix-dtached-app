package com.dtached.sponsor.application;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("SponsorUrlSanitizer")
class SponsorUrlSanitizerTest {

    @Test
    @DisplayName("accepts plain https URL")
    void acceptsHttps() {
        Optional<URI> result = SponsorUrlSanitizer.safeHttpsOrHttp("https://acme.example/x");
        assertThat(result).isPresent();
        assertThat(result.get().getHost()).isEqualTo("acme.example");
    }

    @Test
    @DisplayName("accepts plain http URL")
    void acceptsHttp() {
        Optional<URI> result = SponsorUrlSanitizer.safeHttpsOrHttp("http://acme.example");
        assertThat(result).isPresent();
    }

    @Test
    @DisplayName("accepts mixed-case scheme")
    void acceptsMixedCaseScheme() {
        Optional<URI> result = SponsorUrlSanitizer.safeHttpsOrHttp("HTTPS://acme.example");
        assertThat(result).isPresent();
    }

    @Test
    @DisplayName("trims leading/trailing whitespace")
    void trimsWhitespace() {
        Optional<URI> result = SponsorUrlSanitizer.safeHttpsOrHttp("  https://acme.example  ");
        assertThat(result).isPresent();
    }

    @Test
    @DisplayName("rejects null")
    void rejectsNull() {
        assertThat(SponsorUrlSanitizer.safeHttpsOrHttp(null)).isEmpty();
    }

    @Test
    @DisplayName("rejects blank")
    void rejectsBlank() {
        assertThat(SponsorUrlSanitizer.safeHttpsOrHttp("   ")).isEmpty();
    }

    @Test
    @DisplayName("rejects javascript: scheme")
    void rejectsJavascriptScheme() {
        assertThat(SponsorUrlSanitizer.safeHttpsOrHttp("javascript:alert(1)")).isEmpty();
    }

    @Test
    @DisplayName("rejects data: scheme")
    void rejectsDataScheme() {
        assertThat(SponsorUrlSanitizer.safeHttpsOrHttp("data:text/html,<script>1</script>")).isEmpty();
    }

    @Test
    @DisplayName("rejects file: scheme")
    void rejectsFileScheme() {
        assertThat(SponsorUrlSanitizer.safeHttpsOrHttp("file:///etc/passwd")).isEmpty();
    }

    @Test
    @DisplayName("rejects mailto: scheme")
    void rejectsMailtoScheme() {
        assertThat(SponsorUrlSanitizer.safeHttpsOrHttp("mailto:foo@bar.com")).isEmpty();
    }

    @Test
    @DisplayName("rejects ftp: scheme")
    void rejectsFtpScheme() {
        assertThat(SponsorUrlSanitizer.safeHttpsOrHttp("ftp://acme.example/file.zip")).isEmpty();
    }

    @Test
    @DisplayName("rejects scheme-less relative URL")
    void rejectsRelative() {
        assertThat(SponsorUrlSanitizer.safeHttpsOrHttp("/just/a/path")).isEmpty();
    }

    @Test
    @DisplayName("rejects scheme with no host")
    void rejectsNoHost() {
        assertThat(SponsorUrlSanitizer.safeHttpsOrHttp("https://")).isEmpty();
    }

    @Test
    @DisplayName("rejects malformed input that throws from URI.create")
    void rejectsMalformed() {
        // Raw spaces inside the authority make URI.create throw IAE.
        assertThat(SponsorUrlSanitizer.safeHttpsOrHttp("https://acme example.com/path")).isEmpty();
    }
}
