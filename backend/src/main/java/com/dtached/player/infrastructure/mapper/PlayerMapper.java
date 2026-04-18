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

    @Mapping(target = "name", expression = "java(player.getFullName())")
    @Mapping(target = "teamName", expression = "java(player.getTeam() != null ? player.getTeam().getName() : null)")
    @Mapping(target = "teamLogoUrl", expression = "java(player.getTeam() != null ? player.getTeam().getLogoUrl() : null)")
    @Mapping(source = "photoUrl", target = "photo")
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
     */
    @Mapping(source = "provinceState", target = "province")
    public abstract PlayerSummaryDTO toSummaryDTO(Player player);

    public abstract List<PlayerSummaryDTO> toSummaryDTOList(List<Player> players);

    @AfterMapping
    protected void fillCardSerial(Player player, @MappingTarget PlayerDTO dto) {
        dto.setCardSerial(cardSerialGenerator.serialFor(player.getId()));
    }
}
