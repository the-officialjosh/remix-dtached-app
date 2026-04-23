package com.dtached.uniform.infrastructure.repository;

import com.dtached.uniform.domain.entity.UniformRequestRosterItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface UniformRequestRosterItemRepository extends JpaRepository<UniformRequestRosterItem, Long> {
    List<UniformRequestRosterItem> findByUniformRequestIdOrderByJerseyNumberAsc(Long requestId);
}
