package com.dtached.sponsor.application.service;

import com.dtached.audit.application.service.AuditService;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.event.infrastructure.repository.EventRepository;
import com.dtached.sponsor.api.dto.request.SponsorPlacementCreateRequest;
import com.dtached.sponsor.api.dto.request.SponsorPlacementUpdateRequest;
import com.dtached.sponsor.api.dto.response.PublicSponsorResponse;
import com.dtached.sponsor.api.dto.response.SponsorPlacementResponse;
import com.dtached.sponsor.domain.entity.Sponsor;
import com.dtached.sponsor.domain.entity.SponsorPlacement;
import com.dtached.sponsor.domain.enums.SponsorSlot;
import com.dtached.sponsor.infrastructure.mapper.SponsorPlacementMapper;
import com.dtached.sponsor.infrastructure.repository.SponsorPlacementRepository;
import com.dtached.sponsor.infrastructure.repository.SponsorRepository;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.web.server.ResponseStatusException;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("SponsorPlacementService")
class SponsorPlacementServiceTest {

    @Mock private SponsorPlacementRepository placementRepository;
    @Mock private SponsorRepository sponsorRepository;
    @Mock private EventRepository eventRepository;
    @Mock private SponsorPlacementMapper placementMapper;
    @Mock private AuditService auditService;
    @Mock private SponsorSlotConfigService slotConfigService;

    @InjectMocks private SponsorPlacementService service;

    private Sponsor sponsor(Long id, String name) {
        return Sponsor.builder().id(id).name(name).isActive(true).build();
    }

    private TournamentEvent event(Long id, String slug) {
        TournamentEvent e = TournamentEvent.builder().id(id).name("E" + id).build();
        e.setSlug(slug);
        return e;
    }

    private SponsorPlacement placement(Long id, Sponsor s, TournamentEvent e, SponsorSlot slot) {
        return SponsorPlacement.builder()
                .id(id)
                .sponsor(s)
                .event(e)
                .slot(slot)
                .clickCount(0L)
                .build();
    }

    private SponsorPlacementResponse response(Long id) {
        return new SponsorPlacementResponse(
                id, 100L, 1L, "Acme", null, null,
                SponsorSlot.HERO, null, null, 0L,
                LocalDateTime.now(), LocalDateTime.now());
    }

    // ─── listByEvent() ───

    @Nested
    @DisplayName("listByEvent()")
    class ListByEvent {

        @Test
        @DisplayName("delegates to repository and mapper")
        void returnsMapped() {
            SponsorPlacement p = placement(1L, sponsor(1L, "Acme"), event(100L, "e1"), SponsorSlot.HERO);
            when(placementRepository.findByEventIdWithSponsor(100L)).thenReturn(List.of(p));
            when(placementMapper.toResponseList(List.of(p))).thenReturn(List.of(response(1L)));

            List<SponsorPlacementResponse> result = service.listByEvent(100L);

            assertThat(result).hasSize(1);
            assertThat(result.get(0).id()).isEqualTo(1L);
        }
    }

    // ─── create() ───

    @Nested
    @DisplayName("create()")
    class Create {

        @Test
        @DisplayName("persists placement, writes audit log, returns mapped response")
        void happyPath() {
            SponsorPlacementCreateRequest req = new SponsorPlacementCreateRequest(
                    1L, 100L, SponsorSlot.HERO, null, null);
            Sponsor s = sponsor(1L, "Acme");
            TournamentEvent e = event(100L, "e1");
            SponsorPlacement saved = placement(5L, s, e, SponsorSlot.HERO);

            when(sponsorRepository.findById(1L)).thenReturn(Optional.of(s));
            when(eventRepository.findById(100L)).thenReturn(Optional.of(e));
            when(slotConfigService.getMaxPlacements(SponsorSlot.HERO)).thenReturn(3);
            when(placementRepository.countByEventIdAndSlot(100L, SponsorSlot.HERO)).thenReturn(0L);
            when(placementRepository.save(any(SponsorPlacement.class)))
                    .thenAnswer(inv -> {
                        SponsorPlacement p = inv.getArgument(0);
                        p.setId(5L);
                        return p;
                    });
            when(placementMapper.toResponse(any())).thenReturn(response(5L));

            SponsorPlacementResponse result = service.create(req);

            assertThat(result.id()).isEqualTo(5L);
            ArgumentCaptor<SponsorPlacement> captor = ArgumentCaptor.forClass(SponsorPlacement.class);
            verify(placementRepository).save(captor.capture());
            assertThat(captor.getValue().getSponsor()).isSameAs(s);
            assertThat(captor.getValue().getEvent()).isSameAs(e);
            assertThat(captor.getValue().getSlot()).isEqualTo(SponsorSlot.HERO);
            assertThat(captor.getValue().getClickCount()).isEqualTo(0L);
            verify(auditService).logAction(
                    eq("SPONSOR_PLACEMENT"), eq(5L), eq("CREATE"), isNull(), isNull(), anyString());
            assertThat(saved).isNotNull();
        }

        @Test
        @DisplayName("throws EntityNotFoundException when sponsor is missing")
        void throwsWhenSponsorMissing() {
            SponsorPlacementCreateRequest req = new SponsorPlacementCreateRequest(
                    99L, 100L, SponsorSlot.HERO, null, null);
            when(sponsorRepository.findById(99L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.create(req))
                    .isInstanceOf(EntityNotFoundException.class)
                    .hasMessageContaining("99");

            verify(placementRepository, never()).save(any());
        }

        @Test
        @DisplayName("throws EntityNotFoundException when event is missing")
        void throwsWhenEventMissing() {
            SponsorPlacementCreateRequest req = new SponsorPlacementCreateRequest(
                    1L, 999L, SponsorSlot.HERO, null, null);
            when(sponsorRepository.findById(1L)).thenReturn(Optional.of(sponsor(1L, "Acme")));
            when(eventRepository.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.create(req))
                    .isInstanceOf(EntityNotFoundException.class)
                    .hasMessageContaining("999");

            verify(placementRepository, never()).save(any());
        }

        @Test
        @DisplayName("rejects with 400 when (event, slot) is at the configured cap")
        void rejectsAtSlotCap() {
            SponsorPlacementCreateRequest req = new SponsorPlacementCreateRequest(
                    1L, 100L, SponsorSlot.HERO, null, null);
            Sponsor s = sponsor(1L, "Acme");
            TournamentEvent e = event(100L, "e1");

            when(sponsorRepository.findById(1L)).thenReturn(Optional.of(s));
            when(eventRepository.findById(100L)).thenReturn(Optional.of(e));
            when(slotConfigService.getMaxPlacements(SponsorSlot.HERO)).thenReturn(1);
            when(placementRepository.countByEventIdAndSlot(100L, SponsorSlot.HERO)).thenReturn(1L);

            assertThatThrownBy(() -> service.create(req))
                    .isInstanceOf(ResponseStatusException.class)
                    .hasMessageContaining("max")
                    .hasMessageContaining("HERO");

            verify(placementRepository, never()).save(any());
        }

        @Test
        @DisplayName("swallows audit-log failures — placement is still returned")
        void swallowsAuditFailure() {
            SponsorPlacementCreateRequest req = new SponsorPlacementCreateRequest(
                    1L, 100L, SponsorSlot.FOOTER, null, null);
            Sponsor s = sponsor(1L, "Acme");
            TournamentEvent e = event(100L, "e1");

            when(sponsorRepository.findById(1L)).thenReturn(Optional.of(s));
            when(eventRepository.findById(100L)).thenReturn(Optional.of(e));
            when(slotConfigService.getMaxPlacements(SponsorSlot.FOOTER)).thenReturn(5);
            when(placementRepository.countByEventIdAndSlot(100L, SponsorSlot.FOOTER)).thenReturn(0L);
            when(placementRepository.save(any(SponsorPlacement.class)))
                    .thenAnswer(inv -> {
                        SponsorPlacement p = inv.getArgument(0);
                        p.setId(7L);
                        return p;
                    });
            when(placementMapper.toResponse(any())).thenReturn(response(7L));
            doThrow(new RuntimeException("audit db down"))
                    .when(auditService)
                    .logAction(anyString(), anyLong(), anyString(), any(), any(), anyString());

            SponsorPlacementResponse result = service.create(req);

            assertThat(result.id()).isEqualTo(7L);
        }
    }

    // ─── update() ───

    @Nested
    @DisplayName("update()")
    class Update {

        @Test
        @DisplayName("applies mapper update, saves, writes audit log")
        void happyPath() {
            Sponsor s = sponsor(1L, "Acme");
            TournamentEvent e = event(100L, "e1");
            SponsorPlacement existing = placement(5L, s, e, SponsorSlot.HERO);
            SponsorPlacementUpdateRequest req = new SponsorPlacementUpdateRequest(
                    null, null, SponsorSlot.FOOTER, null, null);

            when(placementRepository.findById(5L)).thenReturn(Optional.of(existing));
            when(placementRepository.save(existing)).thenReturn(existing);
            when(placementMapper.toResponse(existing)).thenReturn(response(5L));

            SponsorPlacementResponse result = service.update(5L, req);

            assertThat(result.id()).isEqualTo(5L);
            verify(placementMapper).updateEntityFromRequest(req, existing);
            verify(auditService).logAction(
                    eq("SPONSOR_PLACEMENT"), eq(5L), eq("UPDATE"), isNull(), isNull(), anyString());
        }

        @Test
        @DisplayName("throws EntityNotFoundException when placement is missing")
        void throwsWhenMissing() {
            SponsorPlacementUpdateRequest req = new SponsorPlacementUpdateRequest(
                    null, null, null, null, null);
            when(placementRepository.findById(77L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.update(77L, req))
                    .isInstanceOf(EntityNotFoundException.class);

            verify(placementRepository, never()).save(any());
        }
    }

    // ─── softDelete() ───

    @Nested
    @DisplayName("softDelete()")
    class SoftDelete {

        @Test
        @DisplayName("sets deletedAt, saves entity, writes audit log")
        void setsDeletedAt() {
            Sponsor s = sponsor(1L, "Acme");
            TournamentEvent e = event(100L, "e1");
            SponsorPlacement existing = placement(9L, s, e, SponsorSlot.HERO);
            when(placementRepository.findById(9L)).thenReturn(Optional.of(existing));

            service.softDelete(9L);

            assertThat(existing.getDeletedAt()).isNotNull();
            verify(placementRepository).save(existing);
            verify(auditService).logAction(
                    eq("SPONSOR_PLACEMENT"), eq(9L), eq("DELETE"), isNull(), isNull(), anyString());
        }
    }

    // ─── listPublicByEventSlug() ───

    @Nested
    @DisplayName("listPublicByEventSlug()")
    class ListPublicByEventSlug {

        @Test
        @DisplayName("resolves slug to event and returns mapped public responses")
        void happyPath() {
            TournamentEvent e = event(100L, "spring-cup");
            Sponsor s = sponsor(1L, "Acme");
            SponsorPlacement p = placement(5L, s, e, SponsorSlot.HERO);
            PublicSponsorResponse pub = new PublicSponsorResponse(5L, "Acme", null, null, SponsorSlot.HERO);

            when(eventRepository.findBySlug("spring-cup")).thenReturn(Optional.of(e));
            when(placementRepository.findActiveByEventIdWithSponsor(eq(100L), any(LocalDateTime.class)))
                    .thenReturn(List.of(p));
            when(placementMapper.toPublicResponseList(List.of(p))).thenReturn(List.of(pub));

            List<PublicSponsorResponse> result = service.listPublicByEventSlug("spring-cup");

            assertThat(result).containsExactly(pub);
        }

        @Test
        @DisplayName("passes current timestamp to the repository for date-window filtering")
        void passesNowToRepository() {
            TournamentEvent e = event(100L, "spring-cup");
            when(eventRepository.findBySlug("spring-cup")).thenReturn(Optional.of(e));
            when(placementRepository.findActiveByEventIdWithSponsor(eq(100L), any(LocalDateTime.class)))
                    .thenReturn(List.of());
            when(placementMapper.toPublicResponseList(List.of())).thenReturn(List.of());

            LocalDateTime before = LocalDateTime.now();
            service.listPublicByEventSlug("spring-cup");
            LocalDateTime after = LocalDateTime.now();

            ArgumentCaptor<LocalDateTime> nowCaptor = ArgumentCaptor.forClass(LocalDateTime.class);
            verify(placementRepository).findActiveByEventIdWithSponsor(eq(100L), nowCaptor.capture());
            LocalDateTime captured = nowCaptor.getValue();
            assertThat(captured).isBetween(before, after);
        }

        @Test
        @DisplayName("throws EntityNotFoundException when slug does not resolve")
        void throwsWhenSlugMissing() {
            when(eventRepository.findBySlug("nope")).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.listPublicByEventSlug("nope"))
                    .isInstanceOf(EntityNotFoundException.class)
                    .hasMessageContaining("nope");
        }
    }
}
