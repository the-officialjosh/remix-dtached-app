package com.dtached.dtached.mapper;

import com.dtached.dtached.dto.MediaDTO;
import com.dtached.dtached.model.Media;
import org.mapstruct.*;

import java.util.List;

@Mapper(componentModel = "spring")
public interface MediaMapper {

    @Mapping(source = "player.id", target = "playerId")
    @Mapping(source = "team.id", target = "teamId")
    @Mapping(source = "event.id", target = "eventId")
    @Mapping(source = "event.name", target = "eventName")
    @Mapping(source = "uploadedAt", target = "uploadedAt", dateFormat = "yyyy-MM-dd'T'HH:mm:ss")
    MediaDTO toDTO(Media media);

    List<MediaDTO> toDTOList(List<Media> mediaList);
}
