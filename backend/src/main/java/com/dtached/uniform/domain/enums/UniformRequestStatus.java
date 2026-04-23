package com.dtached.uniform.domain.enums;

public enum UniformRequestStatus {
    DRAFT,
    PENDING,
    QUOTED,
    QUOTE_DECLINED,
    PAID,
    IN_PRODUCTION,
    SHIPPED,
    DELIVERED,
    CANCELLED;

    public boolean isTerminal() {
        return this == DELIVERED || this == CANCELLED;
    }

    public boolean isDraftish() {
        return this == DRAFT;
    }

    public boolean isAdminAdvanceable() {
        return this == PAID || this == IN_PRODUCTION || this == SHIPPED;
    }
}
