package com.dtached.dtached.mapper;

import com.dtached.dtached.dto.NotificationDTO;
import com.dtached.dtached.model.Notification;
import org.mapstruct.*;

import java.util.List;

@Mapper(componentModel = "spring")
public interface NotificationMapper {

    NotificationDTO toDTO(Notification notification);

    List<NotificationDTO> toDTOList(List<Notification> notifications);
}
