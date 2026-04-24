package com.dtached.checkin.application.service;

import com.dtached.checkin.domain.entity.QrSigningSecret;
import com.dtached.checkin.domain.entity.QrSigningSecretStatus;
import com.dtached.checkin.infrastructure.repository.QrSigningSecretRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class QrTokenRotationServiceTest {

    @Mock private QrSigningSecretRepository secretRepository;

    @InjectMocks private QrTokenRotationService service;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(service, "gracePeriodMinutes", 4320);
        when(secretRepository.save(any(QrSigningSecret.class)))
                .thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void rotate_withNoActive_createsNewOnly() {
        when(secretRepository.findByStatus(QrSigningSecretStatus.ACTIVE))
                .thenReturn(Optional.empty());

        QrTokenRotationService.RotateResult result = service.rotate(42L);

        assertThat(result.newLabel()).isNotBlank().endsWith("-primary");
        assertThat(result.deprecatedLabel()).isNull();
        assertThat(result.gracePeriodMinutes()).isEqualTo(4320);

        ArgumentCaptor<QrSigningSecret> saved = ArgumentCaptor.forClass(QrSigningSecret.class);
        verify(secretRepository, times(1)).save(saved.capture());
        QrSigningSecret fresh = saved.getValue();
        assertThat(fresh.getStatus()).isEqualTo(QrSigningSecretStatus.ACTIVE);
        assertThat(fresh.getRotatedByUserId()).isEqualTo(42L);
        assertThat(fresh.getSecretValue()).isNotBlank();
    }

    @Test
    void rotate_withPriorActive_deprecatesPriorAndCreatesNew() {
        QrSigningSecret prior = QrSigningSecret.builder()
                .id(1L)
                .label("old-label")
                .secretValue("old-secret")
                .status(QrSigningSecretStatus.ACTIVE)
                .activatedAt(LocalDateTime.now().minusDays(30))
                .build();
        when(secretRepository.findByStatus(QrSigningSecretStatus.ACTIVE))
                .thenReturn(Optional.of(prior));

        QrTokenRotationService.RotateResult result = service.rotate(7L);

        assertThat(result.deprecatedLabel()).isEqualTo("old-label");
        assertThat(result.newLabel()).isNotEqualTo("old-label");

        ArgumentCaptor<QrSigningSecret> saved = ArgumentCaptor.forClass(QrSigningSecret.class);
        verify(secretRepository, times(2)).save(saved.capture());

        QrSigningSecret deprecatedSave = saved.getAllValues().get(0);
        assertThat(deprecatedSave.getStatus()).isEqualTo(QrSigningSecretStatus.DEPRECATED);
        assertThat(deprecatedSave.getDeprecatedAt()).isNotNull();

        QrSigningSecret freshSave = saved.getAllValues().get(1);
        assertThat(freshSave.getStatus()).isEqualTo(QrSigningSecretStatus.ACTIVE);
        assertThat(freshSave.getSecretValue()).isNotBlank();
    }
}
