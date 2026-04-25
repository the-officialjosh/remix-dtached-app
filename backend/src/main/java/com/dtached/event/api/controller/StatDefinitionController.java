package com.dtached.event.api.controller;

import com.dtached.event.domain.entity.StatDefinition;
import com.dtached.event.domain.enums.StatSportFormat;
import com.dtached.event.infrastructure.repository.StatDefinitionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Public read-only catalog of {@link StatDefinition} rows. Backs the staff
 * scorer stat-entry UI (E.5 / #763) and any other client that needs to render
 * a stat picker without hardcoding labels.
 *
 * <p>Returns a flat shape (id, code, label, sportFormat, side,
 * aggregateType) — sufficient for the picker without leaking ORM internals.
 */
@RestController
@RequestMapping("/api/public/stat-definitions")
@RequiredArgsConstructor
public class StatDefinitionController {

    private final StatDefinitionRepository statDefinitionRepository;

    @GetMapping
    public ResponseEntity<List<StatDefinitionView>> list(
            @RequestParam(value = "format", required = false) String format) {
        List<StatDefinition> rows;
        if (format == null || format.isBlank()) {
            rows = statDefinitionRepository.findAll();
        } else {
            StatSportFormat parsed;
            try {
                parsed = StatSportFormat.valueOf(format.toUpperCase());
            } catch (IllegalArgumentException ex) {
                return ResponseEntity.badRequest().build();
            }
            rows = statDefinitionRepository.findBySportFormat(parsed);
        }
        return ResponseEntity.ok(rows.stream().map(StatDefinitionView::from).toList());
    }

    public record StatDefinitionView(
            Long id,
            String code,
            String label,
            String sportFormat,
            String side,
            String aggregateType
    ) {
        static StatDefinitionView from(StatDefinition d) {
            return new StatDefinitionView(
                    d.getId(),
                    d.getCode(),
                    d.getLabel(),
                    d.getSportFormat() == null ? null : d.getSportFormat().name(),
                    d.getSide() == null ? null : d.getSide().name(),
                    d.getAggregateType() == null ? null : d.getAggregateType().name());
        }
    }
}
