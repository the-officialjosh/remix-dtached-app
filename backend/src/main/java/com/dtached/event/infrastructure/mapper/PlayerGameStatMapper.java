package com.dtached.event.infrastructure.mapper;

import com.dtached.event.api.response.PlayerGameStatDTO;
import com.dtached.event.domain.entity.PlayerGameStat;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring")
public interface PlayerGameStatMapper {

    @Mapping(source = "game.id", target = "gameId")
    @Mapping(source = "player.id", target = "playerId")
    @Mapping(target = "playerName",
             expression = "java(s.getPlayer() == null ? null : s.getPlayer().getFirstName() + \" \" + s.getPlayer().getLastName())")
    @Mapping(source = "statDefinition.id", target = "statDefinitionId")
    @Mapping(source = "statDefinition.code", target = "statCode")
    @Mapping(source = "statDefinition.label", target = "statLabel")
    PlayerGameStatDTO toDTO(PlayerGameStat s);

    List<PlayerGameStatDTO> toDTOList(List<PlayerGameStat> stats);
}
