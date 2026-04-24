package com.dtached.sponsor.application.service;

import com.dtached.audit.application.service.AuditService;
import com.dtached.sponsor.api.dto.request.SponsorCreateRequest;
import com.dtached.sponsor.api.dto.request.SponsorUpdateRequest;
import com.dtached.sponsor.api.dto.response.SponsorResponse;
import com.dtached.sponsor.domain.entity.Sponsor;
import com.dtached.sponsor.infrastructure.mapper.SponsorMapper;
import com.dtached.sponsor.infrastructure.repository.SponsorRepository;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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
@DisplayName("SponsorService")
class SponsorServiceTest {

    @Mock private SponsorRepository sponsorRepository;
    @Mock private SponsorMapper sponsorMapper;
    @Mock private AuditService auditService;

    @InjectMocks private SponsorService sponsorService;

    private Sponsor buildSponsor(Long id, String name) {
        return Sponsor.builder()
                .id(id)
                .name(name)
                .isActive(Boolean.TRUE)
                .build();
    }

    private SponsorResponse buildResponse(Long id, String name) {
        return new SponsorResponse(id, name, null, null, null, true,
                LocalDateTime.now(), LocalDateTime.now());
    }

    // ─── listAll() ───

    @Nested
    @DisplayName("listAll()")
    class ListAll {

        @Test
        @DisplayName("returns mapped responses sorted by name (case-insensitive)")
        void returnsSortedResponses() {
            Sponsor a = buildSponsor(1L, "zebra");
            Sponsor b = buildSponsor(2L, "Alpha");
            Sponsor c = buildSponsor(3L, "mango");
            when(sponsorRepository.findAll()).thenReturn(List.of(a, b, c));
            when(sponsorMapper.toResponseList(any())).thenAnswer(invocation -> {
                @SuppressWarnings("unchecked")
                List<Sponsor> input = invocation.getArgument(0);
                return input.stream()
                        .map(s -> buildResponse(s.getId(), s.getName()))
                        .toList();
            });

            List<SponsorResponse> result = sponsorService.listAll();

            assertThat(result).extracting(SponsorResponse::name)
                    .containsExactly("Alpha", "mango", "zebra");
        }
    }

    // ─── getById() ───

    @Nested
    @DisplayName("getById()")
    class GetById {

        @Test
        @DisplayName("throws EntityNotFoundException when sponsor is missing or soft-deleted")
        void throwsWhenMissing() {
            when(sponsorRepository.findById(42L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> sponsorService.getById(42L))
                    .isInstanceOf(EntityNotFoundException.class)
                    .hasMessageContaining("42");
        }
    }

    // ─── create() ───

    @Nested
    @DisplayName("create()")
    class Create {

        @Test
        @DisplayName("saves entity, writes audit log, returns mapped response")
        void createsAndAudits() {
            SponsorCreateRequest req = new SponsorCreateRequest(
                    "Nike", "https://nike.com/logo.png", "https://nike.com", "desc", Boolean.TRUE);
            Sponsor draft = buildSponsor(null, "Nike");
            Sponsor saved = buildSponsor(10L, "Nike");
            SponsorResponse response = buildResponse(10L, "Nike");

            when(sponsorMapper.toEntity(req)).thenReturn(draft);
            when(sponsorRepository.save(draft)).thenReturn(saved);
            when(sponsorMapper.toResponse(saved)).thenReturn(response);

            SponsorResponse result = sponsorService.create(req);

            assertThat(result).isEqualTo(response);
            verify(auditService).logAction(
                    eq("SPONSOR"), eq(10L), eq("CREATE"), isNull(), isNull(),
                    eq("Admin created sponsor: Nike"));
        }

        @Test
        @DisplayName("defaults isActive to TRUE when request omits it")
        void defaultsIsActiveTrue() {
            SponsorCreateRequest req = new SponsorCreateRequest(
                    "Adidas", null, null, null, null);
            Sponsor draft = Sponsor.builder().name("Adidas").build(); // no isActive
            when(sponsorMapper.toEntity(req)).thenReturn(draft);
            when(sponsorRepository.save(any(Sponsor.class))).thenAnswer(invocation -> {
                Sponsor s = invocation.getArgument(0);
                s.setId(11L);
                return s;
            });
            when(sponsorMapper.toResponse(any())).thenReturn(buildResponse(11L, "Adidas"));

            sponsorService.create(req);

            ArgumentCaptor<Sponsor> captor = ArgumentCaptor.forClass(Sponsor.class);
            verify(sponsorRepository).save(captor.capture());
            assertThat(captor.getValue().getIsActive()).isTrue();
        }

        @Test
        @DisplayName("swallows audit-log failures — sponsor is still returned")
        void swallowsAuditFailure() {
            SponsorCreateRequest req = new SponsorCreateRequest(
                    "Puma", null, null, null, Boolean.TRUE);
            Sponsor draft = buildSponsor(null, "Puma");
            Sponsor saved = buildSponsor(12L, "Puma");
            SponsorResponse response = buildResponse(12L, "Puma");

            when(sponsorMapper.toEntity(req)).thenReturn(draft);
            when(sponsorRepository.save(draft)).thenReturn(saved);
            when(sponsorMapper.toResponse(saved)).thenReturn(response);
            doThrow(new RuntimeException("audit db down"))
                    .when(auditService)
                    .logAction(anyString(), anyLong(), anyString(), any(), any(), anyString());

            SponsorResponse result = sponsorService.create(req);

            assertThat(result).isEqualTo(response);
            verify(sponsorRepository).save(draft);
        }
    }

    // ─── update() ───

    @Nested
    @DisplayName("update()")
    class Update {

        @Test
        @DisplayName("throws EntityNotFoundException when sponsor is missing")
        void throwsWhenMissing() {
            SponsorUpdateRequest req = new SponsorUpdateRequest(
                    "x", null, null, null, null);
            when(sponsorRepository.findById(77L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> sponsorService.update(77L, req))
                    .isInstanceOf(EntityNotFoundException.class);

            verify(sponsorRepository, never()).save(any());
            verify(auditService, never())
                    .logAction(anyString(), anyLong(), anyString(), any(), any(), anyString());
        }

        @Test
        @DisplayName("applies mapper update, saves, writes audit log")
        void happyPath() {
            Sponsor existing = buildSponsor(5L, "Old");
            Sponsor after = buildSponsor(5L, "New");
            SponsorUpdateRequest req = new SponsorUpdateRequest(
                    "New", null, null, null, Boolean.FALSE);
            SponsorResponse response = buildResponse(5L, "New");

            when(sponsorRepository.findById(5L)).thenReturn(Optional.of(existing));
            when(sponsorRepository.save(existing)).thenReturn(after);
            when(sponsorMapper.toResponse(after)).thenReturn(response);

            SponsorResponse result = sponsorService.update(5L, req);

            assertThat(result).isEqualTo(response);
            verify(sponsorMapper).updateEntityFromRequest(req, existing);
            verify(auditService).logAction(
                    eq("SPONSOR"), eq(5L), eq("UPDATE"), isNull(), isNull(),
                    eq("Admin updated sponsor: New"));
        }
    }

    // ─── softDelete() ───

    @Nested
    @DisplayName("softDelete()")
    class SoftDelete {

        @Test
        @DisplayName("sets deletedAt, saves entity, writes audit log")
        void setsDeletedAt() {
            Sponsor existing = buildSponsor(9L, "Gone");
            when(sponsorRepository.findById(9L)).thenReturn(Optional.of(existing));

            sponsorService.softDelete(9L);

            assertThat(existing.getDeletedAt()).isNotNull();
            verify(sponsorRepository).save(existing);
            verify(auditService).logAction(
                    eq("SPONSOR"), eq(9L), eq("DELETE"), isNull(), isNull(),
                    eq("Admin soft-deleted sponsor: Gone"));
        }

        @Test
        @DisplayName("throws EntityNotFoundException when sponsor is missing")
        void throwsWhenMissing() {
            when(sponsorRepository.findById(50L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> sponsorService.softDelete(50L))
                    .isInstanceOf(EntityNotFoundException.class);

            verify(sponsorRepository, never()).save(any());
        }
    }
}
