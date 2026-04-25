package com.dtached.admin.api.request;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Partial-update payload for {@code PATCH /api/admin/games/{id}} — A.9
 * / #731.
 *
 * <p>All fields are optional. The service interprets missing keys as
 * "leave unchanged". Conventions for the two text fields:
 * <ul>
 *   <li>{@code roundLabel} and {@code notes}: the empty string {@code ""}
 *       clears the value; {@code null} leaves it unchanged.</li>
 *   <li>{@code gameNumber}, {@code startTime}, {@code fieldId}: {@code null}
 *       leaves the field unchanged. Clearing these is not supported through
 *       this endpoint (staff use the full create/update flow instead).</li>
 * </ul>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminGamePatchRequest {

    /** Round label (e.g. {@code "Qualifier 1"}). Empty string clears. */
    private String roundLabel;

    /** Sequential number within a round. Null leaves unchanged. */
    private Integer gameNumber;

    /** Admin notes (re-uses existing {@code games.notes} column). Empty clears. */
    private String notes;

    /** New kickoff timestamp. Triggers conflict detection when combined with {@code fieldId}. */
    private LocalDateTime startTime;

    /** New field assignment. Triggers conflict detection + field-entity lookup. */
    private Long fieldId;
}
