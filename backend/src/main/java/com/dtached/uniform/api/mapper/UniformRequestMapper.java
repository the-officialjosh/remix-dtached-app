package com.dtached.uniform.api.mapper;

import com.dtached.uniform.api.dto.request.RosterItemDto;
import com.dtached.uniform.api.dto.response.UniformRequestResponse;
import com.dtached.uniform.api.dto.response.UniformRequestResponse.RosterItemResponse;
import com.dtached.uniform.api.dto.response.UniformTemplateResponse;
import com.dtached.uniform.domain.entity.UniformRequest;
import com.dtached.uniform.domain.entity.UniformRequestRosterItem;
import com.dtached.uniform.domain.entity.UniformTemplate;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring", uses = UniformFileMapper.class)
public interface UniformRequestMapper {

    @Mapping(target = "teamId",             source = "team.id")
    @Mapping(target = "teamName",           source = "team.name")
    @Mapping(target = "uniformTemplateId",  source = "uniformTemplate.id")
    @Mapping(target = "roster",             source = "roster")
    @Mapping(target = "files",              source = "files")
    UniformRequestResponse toResponse(UniformRequest req);

    @Mapping(target = "id",         source = "id")
    @Mapping(target = "playerId",   source = "player.id")
    RosterItemResponse toRosterResponse(UniformRequestRosterItem item);

    List<UniformRequestResponse> toResponseList(List<UniformRequest> list);

    UniformTemplateResponse toTemplateResponse(UniformTemplate t);

    List<UniformTemplateResponse> toTemplateResponseList(List<UniformTemplate> list);

    default UniformRequestRosterItem fromDto(RosterItemDto dto) {
        return UniformRequestRosterItem.builder()
                .playerName(dto.playerName())
                .jerseyNumber(dto.jerseyNumber())
                .jerseySize(dto.jerseySize())
                .shortsSize(dto.shortsSize())
                .build();
    }
}
