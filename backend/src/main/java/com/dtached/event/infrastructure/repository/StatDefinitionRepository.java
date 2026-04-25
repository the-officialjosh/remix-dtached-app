package com.dtached.event.infrastructure.repository;

import com.dtached.event.domain.entity.StatDefinition;
import com.dtached.event.domain.enums.StatSide;
import com.dtached.event.domain.enums.StatSportFormat;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repository for {@link StatDefinition}.
 *
 * <p>StatDefinition is immutable seed data. Rows are never soft-deleted.
 *
 * <p>References issue #741 — Tournament v2 E.1.
 */
@Repository
public interface StatDefinitionRepository extends JpaRepository<StatDefinition, Long> {

    Optional<StatDefinition> findByCode(String code);

    List<StatDefinition> findBySportFormat(StatSportFormat sportFormat);

    List<StatDefinition> findBySportFormatAndSide(StatSportFormat sportFormat, StatSide side);
}
