package com.dtached.uniform.infrastructure.repository;

import com.dtached.uniform.domain.entity.UniformRequestStatusEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface UniformRequestStatusEventRepository extends JpaRepository<UniformRequestStatusEvent, Long> {
    List<UniformRequestStatusEvent> findByUniformRequestIdOrderByCreatedAtAsc(Long requestId);
}
