package com.dtached.admin.api.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * API representation of a schedule conflict between two games on the same field.
 * {@code gameAId} may equal {@code -1} for candidate-preview conflicts where one
 * side is an unsaved game supplied by the admin UI.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ScheduleConflictDTO {
    private Long gameAId;
    private Long gameBId;
    private Long fieldId;
    private String overlapStart;
    private String overlapEnd;
}
