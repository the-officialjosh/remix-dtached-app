package com.dtached.event.application.service;

import com.dtached.audit.application.service.AuditService;
import com.dtached.event.api.request.FieldBulkConditionUpdateRequest;
import com.dtached.event.domain.entity.Field;
import com.dtached.event.domain.entity.FieldCondition;
import com.dtached.event.infrastructure.mapper.FieldVenueMapper;
import com.dtached.event.infrastructure.repository.FieldRepository;
import com.dtached.event.infrastructure.repository.VenueRepository;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link FieldVenueService#bulkUpdateCondition} — the
 * highest-value behaviour added by A.8 (#730). Verifies one audit entry
 * per affected field and that an unknown id triggers
 * {@link EntityNotFoundException} before any persist.
 */
@ExtendWith(MockitoExtension.class)
class FieldVenueServiceTest {

    @Mock FieldRepository fieldRepository;
    @Mock VenueRepository venueRepository;
    @Mock FieldVenueMapper fieldMapper;
    @Mock AuditService auditService;

    @InjectMocks FieldVenueService service;

    @Test
    void bulkUpdateCondition_appliesConditionToEachFieldAndAuditsOncePerField() {
        Field a = Field.builder().name("A").build();
        a.setId(1L);
        Field b = Field.builder().name("B").build();
        b.setId(2L);
        when(fieldRepository.findAllById(List.of(1L, 2L))).thenReturn(List.of(a, b));
        when(fieldRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));

        FieldBulkConditionUpdateRequest req = new FieldBulkConditionUpdateRequest(
                List.of(1L, 2L), FieldCondition.FAIR, 18, 80, "post-rain");

        service.bulkUpdateCondition(req);

        assertThat(a.getFieldCondition()).isEqualTo(FieldCondition.FAIR);
        assertThat(b.getFieldCondition()).isEqualTo(FieldCondition.FAIR);
        assertThat(a.getWeatherTempCelsius()).isEqualTo(18);
        assertThat(a.getWeatherHumidityPct()).isEqualTo(80);
        assertThat(a.getLastConditionUpdateAt()).isNotNull();
        verify(auditService, times(2)).logAction(
                eq("FIELD"), anyLong(), eq("BULK_CONDITION"), any(), any(), anyString());
    }

    @Test
    void bulkUpdateCondition_throwsWhenAnyIdMissing() {
        Field only = Field.builder().build();
        only.setId(1L);
        when(fieldRepository.findAllById(List.of(1L, 99L))).thenReturn(List.of(only));

        FieldBulkConditionUpdateRequest req = new FieldBulkConditionUpdateRequest(
                List.of(1L, 99L), FieldCondition.GOOD, null, null, null);

        assertThatThrownBy(() -> service.bulkUpdateCondition(req))
                .isInstanceOf(EntityNotFoundException.class);
    }
}
