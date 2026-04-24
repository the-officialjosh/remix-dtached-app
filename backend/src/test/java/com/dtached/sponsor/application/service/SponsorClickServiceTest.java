package com.dtached.sponsor.application.service;

import com.dtached.audit.application.service.AuditService;
import com.dtached.sponsor.application.ClickRateLimiter;
import com.dtached.sponsor.domain.entity.Sponsor;
import com.dtached.sponsor.domain.entity.SponsorPlacement;
import com.dtached.sponsor.domain.enums.SponsorSlot;
import com.dtached.sponsor.infrastructure.repository.SponsorPlacementRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.net.URI;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("SponsorClickService")
class SponsorClickServiceTest {

    @Mock private SponsorPlacementRepository placementRepository;
    @Mock private ClickRateLimiter rateLimiter;
    @Mock private AuditService auditService;

    @InjectMocks private SponsorClickService service;

    private Sponsor sponsor(String url, boolean active) {
        return Sponsor.builder()
                .id(1L)
                .name("Acme")
                .websiteUrl(url)
                .isActive(active)
                .build();
    }

    private SponsorPlacement placement(Long id, Sponsor s) {
        return SponsorPlacement.builder()
                .id(id)
                .sponsor(s)
                .slot(SponsorSlot.HERO)
                .clickCount(0L)
                .build();
    }

    @Test
    @DisplayName("missing placement → empty")
    void missingPlacement() {
        when(placementRepository.findById(99L)).thenReturn(Optional.empty());

        Optional<URI> result = service.recordClickAndResolve(99L, "1.2.3.4");

        assertThat(result).isEmpty();
        verify(placementRepository, never()).incrementClickCount(anyLong());
    }

    @Test
    @DisplayName("inactive sponsor → empty")
    void inactiveSponsor() {
        SponsorPlacement p = placement(5L, sponsor("https://acme.example", false));
        when(placementRepository.findById(5L)).thenReturn(Optional.of(p));

        Optional<URI> result = service.recordClickAndResolve(5L, "1.2.3.4");

        assertThat(result).isEmpty();
        verify(placementRepository, never()).incrementClickCount(anyLong());
    }

    @Test
    @DisplayName("blank website URL → empty")
    void blankUrl() {
        SponsorPlacement p = placement(5L, sponsor("   ", true));
        when(placementRepository.findById(5L)).thenReturn(Optional.of(p));

        Optional<URI> result = service.recordClickAndResolve(5L, "1.2.3.4");

        assertThat(result).isEmpty();
        verify(placementRepository, never()).incrementClickCount(anyLong());
    }

    @Test
    @DisplayName("unsafe javascript: URL → empty, no increment")
    void javascriptUrl() {
        SponsorPlacement p = placement(5L, sponsor("javascript:alert(1)", true));
        when(placementRepository.findById(5L)).thenReturn(Optional.of(p));

        Optional<URI> result = service.recordClickAndResolve(5L, "1.2.3.4");

        assertThat(result).isEmpty();
        verify(placementRepository, never()).incrementClickCount(anyLong());
    }

    @Test
    @DisplayName("valid URL within rate limit → counts and returns URI")
    void happyPathCounts() {
        SponsorPlacement p = placement(5L, sponsor("https://acme.example/x", true));
        when(placementRepository.findById(5L)).thenReturn(Optional.of(p));
        when(rateLimiter.shouldCount("1.2.3.4", 5L)).thenReturn(true);

        Optional<URI> result = service.recordClickAndResolve(5L, "1.2.3.4");

        assertThat(result).isPresent();
        assertThat(result.get().toString()).isEqualTo("https://acme.example/x");
        verify(placementRepository).incrementClickCount(5L);
        verify(auditService).logAction(
                eq("SPONSOR_CLICK"), eq(5L), eq("CLICK"), any(), any(), anyString());
    }

    @Test
    @DisplayName("valid URL exceeding rate limit → returns URI but does not count")
    void rateLimitedStillRedirects() {
        SponsorPlacement p = placement(5L, sponsor("https://acme.example/x", true));
        when(placementRepository.findById(5L)).thenReturn(Optional.of(p));
        when(rateLimiter.shouldCount("1.2.3.4", 5L)).thenReturn(false);

        Optional<URI> result = service.recordClickAndResolve(5L, "1.2.3.4");

        assertThat(result).isPresent();
        verify(placementRepository, never()).incrementClickCount(anyLong());
        verify(auditService, never()).logAction(anyString(), anyLong(), anyString(), any(), any(), anyString());
    }

    @Test
    @DisplayName("audit-log failure does not break the redirect")
    void auditFailureSwallowed() {
        SponsorPlacement p = placement(5L, sponsor("https://acme.example/x", true));
        when(placementRepository.findById(5L)).thenReturn(Optional.of(p));
        when(rateLimiter.shouldCount("1.2.3.4", 5L)).thenReturn(true);
        doThrow(new RuntimeException("audit db down"))
                .when(auditService)
                .logAction(anyString(), anyLong(), anyString(), any(), any(), anyString());

        Optional<URI> result = service.recordClickAndResolve(5L, "1.2.3.4");

        assertThat(result).isPresent();
        verify(placementRepository).incrementClickCount(5L);
    }
}
