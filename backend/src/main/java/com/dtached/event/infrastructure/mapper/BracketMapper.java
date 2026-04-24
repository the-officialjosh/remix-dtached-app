package com.dtached.event.infrastructure.mapper;

import com.dtached.event.api.response.BracketNodeResponseDTO;
import com.dtached.event.api.response.BracketResponseDTO;
import com.dtached.event.domain.entity.Bracket;
import com.dtached.event.domain.entity.BracketNode;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

/**
 * MapStruct mapper for {@link Bracket} and {@link BracketNode} responses.
 *
 * <p>References issue #765 — Tournament v2 B.9.
 */
@Mapper(componentModel = "spring")
public interface BracketMapper {

    @Mapping(source = "event.id", target = "eventId")
    @Mapping(source = "nodes", target = "nodes")
    BracketResponseDTO toDTO(Bracket bracket);

    @Mapping(source = "homeTeam.id", target = "homeTeamId")
    @Mapping(source = "awayTeam.id", target = "awayTeamId")
    @Mapping(source = "winnerAdvancesToNode.id", target = "winnerAdvancesToNodeId")
    @Mapping(source = "loserAdvancesToNode.id", target = "loserAdvancesToNodeId")
    BracketNodeResponseDTO toNodeDTO(BracketNode node);

    List<BracketNodeResponseDTO> toNodeDTOList(List<BracketNode> nodes);
}
