package com.dtached.team.infrastructure.mapper;

import com.dtached.team.api.response.TeamInviteDTO;
import com.dtached.team.domain.entity.TeamInvite;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring")
public interface TeamInviteMapper {

    @Mapping(target = "teamId", source = "team.id")
    @Mapping(target = "teamName", source = "team.name")
    TeamInviteDTO toDTO(TeamInvite invite);

    List<TeamInviteDTO> toDTOList(List<TeamInvite> invites);
}
