package com.dtached.uniform.application.service;

import com.dtached.uniform.application.service.UniformTimelineService.TimelineRange;
import com.dtached.uniform.domain.enums.DesignPath;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class UniformTimelineServiceTest {

    private final UniformTimelineService svc = new UniformTimelineService();

    @Test
    void addBusinessDays_skipsWeekends() {
        LocalDate fri = LocalDate.of(2026, 5, 1);
        assertThat(svc.addBusinessDays(fri, 1)).isEqualTo(LocalDate.of(2026, 5, 4));
    }

    @Test
    void addBusinessDays_zero_returnsSameDate() {
        LocalDate day = LocalDate.of(2026, 5, 15);
        assertThat(svc.addBusinessDays(day, 0)).isEqualTo(day);
    }

    @Test
    void estimateInHandRange_standard_returns20to30BusinessDays() {
        LocalDate monday = LocalDate.of(2026, 5, 4);
        TimelineRange range = svc.estimateInHandRange(monday, DesignPath.STANDARD);
        assertThat(range.earliest()).isEqualTo(svc.addBusinessDays(monday, 20));
        assertThat(range.latest()).isEqualTo(svc.addBusinessDays(monday, 30));
    }

    @Test
    void estimateInHandRange_custom_returns30to40BusinessDays() {
        LocalDate monday = LocalDate.of(2026, 5, 4);
        TimelineRange range = svc.estimateInHandRange(monday, DesignPath.CUSTOM);
        assertThat(range.earliest()).isEqualTo(svc.addBusinessDays(monday, 30));
        assertThat(range.latest()).isEqualTo(svc.addBusinessDays(monday, 40));
    }

    @Test
    void estimateInHandRange_nullPath_defaultsToStandardWindow() {
        LocalDate monday = LocalDate.of(2026, 5, 4);
        TimelineRange range = svc.estimateInHandRange(monday, null);
        assertThat(range.earliest()).isEqualTo(svc.addBusinessDays(monday, 20));
    }
}
