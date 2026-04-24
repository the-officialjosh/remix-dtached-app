package com.dtached.event.infrastructure.repository;

import com.dtached.event.domain.entity.StaffScoreIdempotency;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface StaffScoreIdempotencyRepository
        extends JpaRepository<StaffScoreIdempotency, StaffScoreIdempotency.Key> {
}
