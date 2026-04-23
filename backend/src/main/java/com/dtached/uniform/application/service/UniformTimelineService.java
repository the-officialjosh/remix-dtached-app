package com.dtached.uniform.application.service;

import com.dtached.uniform.domain.enums.DesignPath;
import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.time.LocalDate;

@Service
public class UniformTimelineService {

    public static final int STANDARD_MIN_DAYS = 20;
    public static final int STANDARD_MAX_DAYS = 30;
    public static final int CUSTOM_MIN_DAYS = 30;
    public static final int CUSTOM_MAX_DAYS = 40;

    public LocalDate addBusinessDays(LocalDate start, int businessDays) {
        if (businessDays < 0) throw new IllegalArgumentException("businessDays must be >= 0");
        LocalDate current = start;
        int added = 0;
        while (added < businessDays) {
            current = current.plusDays(1);
            DayOfWeek dow = current.getDayOfWeek();
            if (dow != DayOfWeek.SATURDAY && dow != DayOfWeek.SUNDAY) {
                added++;
            }
        }
        return current;
    }

    public TimelineRange estimateInHandRange(LocalDate fromDate, DesignPath path) {
        int min = (path == DesignPath.CUSTOM) ? CUSTOM_MIN_DAYS : STANDARD_MIN_DAYS;
        int max = (path == DesignPath.CUSTOM) ? CUSTOM_MAX_DAYS : STANDARD_MAX_DAYS;
        return new TimelineRange(addBusinessDays(fromDate, min), addBusinessDays(fromDate, max));
    }

    public record TimelineRange(LocalDate earliest, LocalDate latest) {}
}
