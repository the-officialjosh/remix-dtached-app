package com.dtached.sponsor.application.service;

import com.dtached.audit.application.service.AuditService;
import com.dtached.sponsor.api.dto.request.SponsorSlotConfigUpdateRequest;
import com.dtached.sponsor.api.dto.response.SponsorSlotConfigResponse;
import com.dtached.sponsor.domain.entity.SponsorSlotConfig;
import com.dtached.sponsor.domain.enums.SponsorSlot;
import com.dtached.sponsor.infrastructure.mapper.SponsorSlotConfigMapper;
import com.dtached.sponsor.infrastructure.repository.SponsorSlotConfigRepository;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("SponsorSlotConfigService")
class SponsorSlotConfigServiceTest {

    @Mock private SponsorSlotConfigRepository repository;
    @Mock private SponsorSlotConfigMapper mapper;
    @Mock private AuditService auditService;

    @InjectMocks private SponsorSlotConfigService service;

    private SponsorSlotConfig row(Long id, SponsorSlot slot, int max) {
        return SponsorSlotConfig.builder()
                .id(id)
                .slot(slot)
                .maxPlacements(max)
                .build();
    }

    @Nested
    @DisplayName("listAll()")
    class ListAll {

        @Test
        @DisplayName("orders by SponsorSlot enum ordinal regardless of DB order")
        void ordersByEnumOrdinal() {
            // Repository returns rows in arbitrary order; service must sort them
            // by SponsorSlot.ordinal() so the admin UI can render a stable layout.
            SponsorSlotConfig footer = row(1L, SponsorSlot.FOOTER, 5);
            SponsorSlotConfig hero = row(2L, SponsorSlot.HERO, 1);
            when(repository.findAll()).thenReturn(List.of(footer, hero));
            when(mapper.toResponseList(any())).thenAnswer(inv -> {
                List<SponsorSlotConfig> in = inv.getArgument(0);
                return in.stream()
                        .map(c -> new SponsorSlotConfigResponse(c.getSlot(), c.getMaxPlacements()))
                        .toList();
            });

            List<SponsorSlotConfigResponse> result = service.listAll();

            assertThat(result).extracting(SponsorSlotConfigResponse::slot)
                    .containsExactly(SponsorSlot.HERO, SponsorSlot.FOOTER);
        }
    }

    @Nested
    @DisplayName("getMaxPlacements()")
    class GetMaxPlacements {

        @Test
        @DisplayName("returns configured cap when row exists")
        void returnsConfigured() {
            when(repository.findBySlot(SponsorSlot.HERO))
                    .thenReturn(Optional.of(row(1L, SponsorSlot.HERO, 7)));
            assertThat(service.getMaxPlacements(SponsorSlot.HERO)).isEqualTo(7);
        }

        @Test
        @DisplayName("falls back to Integer.MAX_VALUE when no row is seeded")
        void fallsBack() {
            when(repository.findBySlot(SponsorSlot.HERO)).thenReturn(Optional.empty());
            assertThat(service.getMaxPlacements(SponsorSlot.HERO)).isEqualTo(Integer.MAX_VALUE);
        }
    }

    @Nested
    @DisplayName("update()")
    class Update {

        @Test
        @DisplayName("updates max, saves, writes audit log with before→after")
        void happyPath() {
            SponsorSlotConfig existing = row(3L, SponsorSlot.SCHEDULE_BANNER, 3);
            SponsorSlotConfigUpdateRequest req = new SponsorSlotConfigUpdateRequest(7);

            when(repository.findBySlot(SponsorSlot.SCHEDULE_BANNER)).thenReturn(Optional.of(existing));
            when(repository.save(existing)).thenReturn(existing);
            when(mapper.toResponse(existing))
                    .thenReturn(new SponsorSlotConfigResponse(SponsorSlot.SCHEDULE_BANNER, 7));

            SponsorSlotConfigResponse result = service.update(SponsorSlot.SCHEDULE_BANNER, req);

            assertThat(result.maxPlacements()).isEqualTo(7);
            assertThat(existing.getMaxPlacements()).isEqualTo(7);
            verify(auditService).logAction(
                    eq("SPONSOR_SLOT_CONFIG"), eq(3L), eq("UPDATE"), isNull(), isNull(), anyString());
        }

        @Test
        @DisplayName("throws EntityNotFoundException when slot row is not seeded")
        void throwsWhenMissing() {
            when(repository.findBySlot(SponsorSlot.HERO)).thenReturn(Optional.empty());
            assertThatThrownBy(() ->
                    service.update(SponsorSlot.HERO, new SponsorSlotConfigUpdateRequest(2)))
                    .isInstanceOf(EntityNotFoundException.class);
        }

        @Test
        @DisplayName("audit-log failure does not roll back the update")
        void swallowsAuditFailure() {
            SponsorSlotConfig existing = row(3L, SponsorSlot.HERO, 1);
            when(repository.findBySlot(SponsorSlot.HERO)).thenReturn(Optional.of(existing));
            when(repository.save(existing)).thenReturn(existing);
            when(mapper.toResponse(existing))
                    .thenReturn(new SponsorSlotConfigResponse(SponsorSlot.HERO, 4));
            doThrow(new RuntimeException("audit db down"))
                    .when(auditService)
                    .logAction(anyString(), anyLong(), anyString(), any(), any(), anyString());

            SponsorSlotConfigResponse result =
                    service.update(SponsorSlot.HERO, new SponsorSlotConfigUpdateRequest(4));

            assertThat(result.maxPlacements()).isEqualTo(4);
        }
    }
}
