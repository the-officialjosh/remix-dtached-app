package com.dtached.player.infrastructure.mapper;

import com.dtached.player.api.response.PlayerDTO;
import com.dtached.player.api.response.PlayerSummaryDTO;
import com.dtached.player.domain.entity.Player;
import com.dtached.shared.util.CardSerialGenerator;
import org.mapstruct.*;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;

@Mapper(componentModel = "spring")
public abstract class PlayerMapper {

    @Autowired
    protected CardSerialGenerator cardSerialGenerator;

    // `photo`, `photoUrl`, and `playerPhotoUrl` are all populated in the
    // @AfterMapping hook via resolvePhotoUrl(). MapStruct is told to
    // ignore them here so it doesn't emit its own copy (which would
    // bypass the fallback chain).
    @Mapping(target = "name", expression = "java(player.getFullName())")
    @Mapping(target = "teamName", expression = "java(player.getTeam() != null ? player.getTeam().getName() : null)")
    @Mapping(target = "teamLogoUrl", expression = "java(player.getTeam() != null ? player.getTeam().getLogoUrl() : null)")
    @Mapping(target = "photo", ignore = true)
    @Mapping(target = "photoUrl", ignore = true)
    @Mapping(target = "playerPhotoUrl", ignore = true)
    @Mapping(target = "linkedUserId", expression = "java(player.getUser() != null ? player.getUser().getId().toString() : null)")
    @Mapping(target = "isVerified", expression = "java(Boolean.TRUE.equals(player.getIsVerified()) ? 1 : 0)")
    @Mapping(target = "jerseyConfirmed", expression = "java(Boolean.TRUE.equals(player.getJerseyConfirmed()) ? 1 : 0)")
    @Mapping(target = "totalGames", constant = "0")
    @Mapping(target = "cardSerial", ignore = true)
    @Mapping(target = "instagram", ignore = true)
    @Mapping(target = "pendingTeamName", ignore = true)
    @Mapping(target = "pendingCategory", ignore = true)
    public abstract PlayerDTO toDTO(Player player);

    public abstract List<PlayerDTO> toDTOList(List<Player> players);

    /**
     * Public free-agent projection — maps {@link Player} to the
     * {@link PlayerSummaryDTO} shape used on the coach-side free-agent browse.
     * Replaces the inline {@code PlayerSummaryDTO.builder()} chain that
     * previously lived in {@code PlayerService#getFreeAgents}.
     *
     * <p>The {@code photoUrl} on {@link PlayerSummaryDTO} is populated via
     * the same fallback chain used for {@link PlayerDTO} — see
     * {@link #resolvePhotoUrl(Player)}.
     */
    @Mapping(source = "provinceState", target = "province")
    @Mapping(target = "photoUrl", ignore = true)
    public abstract PlayerSummaryDTO toSummaryDTO(Player player);

    public abstract List<PlayerSummaryDTO> toSummaryDTOList(List<Player> players);

    @AfterMapping
    protected void fillCardSerial(Player player, @MappingTarget PlayerDTO dto) {
        dto.setCardSerial(cardSerialGenerator.serialFor(player.getId()));
    }

    /**
     * Populate the canonical {@code photoUrl} plus the deprecated
     * {@code photo} / {@code playerPhotoUrl} legacy slots on {@link PlayerDTO}
     * so every consumer — whether migrated to the canonical field or still
     * reading the legacy ones — sees the same resolved value during the
     * W3b expand window (issue #688).
     *
     * <p>See {@link #resolvePhotoUrl(Player)} for the precedence rules.
     */
    @AfterMapping
    @SuppressWarnings("deprecation")
    protected void fillPhotoUrl(Player player, @MappingTarget PlayerDTO dto) {
        String resolved = resolvePhotoUrl(player);
        dto.setPhotoUrl(resolved);
        dto.setPhoto(resolved);
        dto.setPlayerPhotoUrl(resolved);
    }

    /** Populate canonical {@code photoUrl} on the summary DTO. */
    @AfterMapping
    protected void fillPhotoUrl(Player player, @MappingTarget PlayerSummaryDTO dto) {
        dto.setPhotoUrl(resolvePhotoUrl(player));
    }

    /**
     * Canonical photo-URL resolution. Precedence, highest first:
     * <ol>
     *   <li>{@code player.photoUrl} — the post-#688 canonical slot.</li>
     *   <li>{@code player.playerPhotoUrl} — legacy "premium pose" column,
     *       still backing historical rows until the V76 backfill lands.</li>
     *   <li>{@code player.user.photoUrl} — the linked user's avatar
     *       (e.g. a Google OAuth photo) when no player-level photo exists.</li>
     * </ol>
     * Returns {@code null} if none of the above are set — callers render
     * their own placeholder.
     */
    protected String resolvePhotoUrl(Player player) {
        if (player == null) {
            return null;
        }
        if (isNotBlank(player.getPhotoUrl())) {
            return player.getPhotoUrl();
        }
        @SuppressWarnings("deprecation")
        String legacyPlayerPhoto = player.getPlayerPhotoUrl();
        if (isNotBlank(legacyPlayerPhoto)) {
            return legacyPlayerPhoto;
        }
        if (player.getUser() != null && isNotBlank(player.getUser().getPhotoUrl())) {
            return player.getUser().getPhotoUrl();
        }
        return null;
    }

    private static boolean isNotBlank(String s) {
        return s != null && !s.isBlank();
    }
}
