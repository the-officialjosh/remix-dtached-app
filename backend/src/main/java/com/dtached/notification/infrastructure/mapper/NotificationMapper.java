package com.dtached.notification.infrastructure.mapper;

import com.dtached.notification.api.response.NotificationDTO;
import com.dtached.notification.domain.entity.Notification;
import org.mapstruct.*;

import java.util.List;

@Mapper(componentModel = "spring")
public interface NotificationMapper {

    NotificationDTO toDTO(Notification notification);

    List<NotificationDTO> toDTOList(List<Notification> notifications);
}
