package com.dtached.media.infrastructure.mapper;

import com.dtached.media.api.response.MediaDTO;
import com.dtached.media.domain.entity.Media;
import org.mapstruct.*;

import java.util.List;

@Mapper(componentModel = "spring")
public interface MediaMapper {

    @Mapping(source = "player.id", target = "playerId")
    @Mapping(source = "team.id", target = "teamId")
    @Mapping(source = "event.id", target = "eventId")
    @Mapping(source = "event.name", target = "eventName")
    @Mapping(source = "uploadedAt", target = "uploadedAt", dateFormat = "yyyy-MM-dd'T'HH:mm:ss")
    @Mapping(source = "publishedAt", target = "publishedAt", dateFormat = "yyyy-MM-dd'T'HH:mm:ss")
    @Mapping(expression = "java(media.getVisibility() != null ? media.getVisibility().name() : null)",
             target = "visibility")
    MediaDTO toDTO(Media media);

    List<MediaDTO> toDTOList(List<Media> mediaList);
}
