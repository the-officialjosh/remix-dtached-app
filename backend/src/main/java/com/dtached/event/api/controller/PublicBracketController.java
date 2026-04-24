package com.dtached.event.api.controller;

import com.dtached.event.api.response.BracketResponseDTO;
import com.dtached.event.domain.entity.Bracket;
import com.dtached.event.domain.enums.BracketType;
import com.dtached.event.infrastructure.mapper.BracketMapper;
import com.dtached.event.infrastructure.repository.BracketRepository;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/**
 * Public (no-auth) read surface for the bracket tree. Consumed by the public
 * tournament bracket page to render the bracket view.
 *
 * <p>Two entry-points:
 * <ul>
 *   <li>{@code GET /api/public/brackets/{bracketId}} — fetch a single
 *       bracket by id.</li>
 *   <li>{@code GET /api/public/events/{eventId}/brackets?type=SINGLE_ELIM}
 *       — list every bracket for an event, optionally filtered by type.</li>
 * </ul>
 *
 * <p>Issue #788 — Tournament v2 B.12 (backend slice; frontend SVG/flex
 * rendering tracked as a follow-up).
 */
@RestController
@RequestMapping("/api/public")
@RequiredArgsConstructor
public class PublicBracketController {

    private final BracketRepository bracketRepository;
    private final BracketMapper     bracketMapper;

    @GetMapping("/brackets/{bracketId}")
    public ResponseEntity<BracketResponseDTO> getBracket(@PathVariable Long bracketId) {
        Bracket bracket = bracketRepository.findById(bracketId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Bracket not found: id=" + bracketId));
        return ResponseEntity.ok(bracketMapper.toDTO(bracket));
    }

    @GetMapping("/events/{eventId}/brackets")
    public ResponseEntity<List<BracketResponseDTO>> listBracketsForEvent(
            @PathVariable Long eventId,
            @RequestParam(value = "type", required = false) BracketType type) {

        List<Bracket> brackets = (type == null)
                ? bracketRepository.findByEventId(eventId)
                : bracketRepository.findByEventIdAndBracketType(eventId, type)
                        .map(List::of).orElseGet(List::of);

        return ResponseEntity.ok(brackets.stream().map(bracketMapper::toDTO).toList());
    }
}
