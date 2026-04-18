package com.dtached.player.infrastructure.mapper;

import com.dtached.player.api.response.PlayerDTO;
import com.dtached.player.api.response.PlayerSummaryDTO;
import com.dtached.player.domain.entity.Player;
import org.mapstruct.*;

import java.util.List;

@Mapper(componentModel = "spring")
public interface PlayerMapper {

    @Mapping(target = "name", expression = "java(player.getFullName())")
    @Mapping(target = "teamName", expression = "java(player.getTeam() != null ? player.getTeam().getName() : null)")
    @Mapping(source = "photoUrl", target = "photo")
    @Mapping(target = "linkedUserId", expression = "java(player.getUser() != null ? player.getUser().getId().toString() : null)")
    @Mapping(target = "isVerified", expression = "java(Boolean.TRUE.equals(player.getIsVerified()) ? 1 : 0)")
    @Mapping(target = "jerseyConfirmed", expression = "java(Boolean.TRUE.equals(player.getJerseyConfirmed()) ? 1 : 0)")
    @Mapping(target = "instagram", ignore = true)
    @Mapping(target = "pendingTeamName", ignore = true)
    @Mapping(target = "pendingCategory", ignore = true)
    PlayerDTO toDTO(Player player);

    List<PlayerDTO> toDTOList(List<Player> players);

    /**
     * Public free-agent projection — maps {@link Player} to the
     * {@link PlayerSummaryDTO} shape used on the coach-side free-agent browse.
     * Replaces the inline {@code PlayerSummaryDTO.builder()} chain that
     * previously lived in {@code PlayerService#getFreeAgents}.
     */
    @Mapping(source = "provinceState", target = "province")
    PlayerSummaryDTO toSummaryDTO(Player player);

    List<PlayerSummaryDTO> toSummaryDTOList(List<Player> players);
}
