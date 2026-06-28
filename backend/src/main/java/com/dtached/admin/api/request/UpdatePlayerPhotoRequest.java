package com.dtached.admin.api.request;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request body for {@code PUT /api/admin/players/{id}/photo} (#975).
 *
 * <p>Both fields are optional: a {@code null} leaves the stored value
 * unchanged. This is a dedicated endpoint rather than a reuse of the player
 * upsert so that setting a headshot never touches name/team — the upsert path
 * releases a player from their team when no {@code teamId} is sent, and the
 * admin players list (PlayerDTO) carries no team id to send back.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdatePlayerPhotoRequest {

    @Size(max = 1024, message = "photoUrl too long")
    private String photoUrl;

    @Size(max = 1024, message = "cardPhotoUrl too long")
    private String cardPhotoUrl;
}
