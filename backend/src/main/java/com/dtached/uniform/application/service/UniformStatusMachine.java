package com.dtached.uniform.application.service;

import com.dtached.uniform.domain.enums.UniformRequestStatus;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

@Component
public class UniformStatusMachine {

    private static final Map<UniformRequestStatus, Set<UniformRequestStatus>> ALLOWED;

    static {
        ALLOWED = new EnumMap<>(UniformRequestStatus.class);
        ALLOWED.put(UniformRequestStatus.DRAFT,
                EnumSet.of(UniformRequestStatus.PENDING, UniformRequestStatus.CANCELLED));
        ALLOWED.put(UniformRequestStatus.PENDING,
                EnumSet.of(UniformRequestStatus.QUOTED, UniformRequestStatus.CANCELLED));
        ALLOWED.put(UniformRequestStatus.QUOTED,
                EnumSet.of(UniformRequestStatus.QUOTED, UniformRequestStatus.PAID,
                           UniformRequestStatus.QUOTE_DECLINED, UniformRequestStatus.CANCELLED));
        ALLOWED.put(UniformRequestStatus.QUOTE_DECLINED,
                EnumSet.of(UniformRequestStatus.PENDING, UniformRequestStatus.CANCELLED));
        ALLOWED.put(UniformRequestStatus.PAID,
                EnumSet.of(UniformRequestStatus.IN_PRODUCTION, UniformRequestStatus.CANCELLED));
        ALLOWED.put(UniformRequestStatus.IN_PRODUCTION,
                EnumSet.of(UniformRequestStatus.SHIPPED, UniformRequestStatus.CANCELLED));
        ALLOWED.put(UniformRequestStatus.SHIPPED,
                EnumSet.of(UniformRequestStatus.DELIVERED, UniformRequestStatus.CANCELLED));
        ALLOWED.put(UniformRequestStatus.DELIVERED, EnumSet.noneOf(UniformRequestStatus.class));
        ALLOWED.put(UniformRequestStatus.CANCELLED, EnumSet.noneOf(UniformRequestStatus.class));
    }

    public boolean canTransition(UniformRequestStatus from, UniformRequestStatus to) {
        if (from == null || to == null) return false;
        return ALLOWED.getOrDefault(from, EnumSet.noneOf(UniformRequestStatus.class)).contains(to);
    }

    public void assertTransition(UniformRequestStatus from, UniformRequestStatus to) {
        if (!canTransition(from, to)) {
            throw new IllegalStateException(
                    "Illegal uniform request status transition: " + from + " -> " + to);
        }
    }
}
