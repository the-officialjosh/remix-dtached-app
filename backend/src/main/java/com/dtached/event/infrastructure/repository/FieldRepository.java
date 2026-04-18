package com.dtached.event.infrastructure.repository;

import com.dtached.event.domain.entity.Field;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface FieldRepository extends JpaRepository<Field, Long> {
    List<Field> findByEventId(Long eventId);
}
