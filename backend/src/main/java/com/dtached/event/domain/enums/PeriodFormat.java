package com.dtached.event.domain.enums;

/**
 * Division-level game format (plan C.5 / #754). Drives max period count and
 * clock reset duration. {@code TWO_HALVES} is the 7v7 default; {@code
 * FOUR_QUARTERS} is used by 5v5 and some youth divisions.
 */
public enum PeriodFormat {
    TWO_HALVES(2),
    FOUR_QUARTERS(4);

    private final int maxPeriods;

    PeriodFormat(int maxPeriods) {
        this.maxPeriods = maxPeriods;
    }

    public int getMaxPeriods() {
        return maxPeriods;
    }
}
