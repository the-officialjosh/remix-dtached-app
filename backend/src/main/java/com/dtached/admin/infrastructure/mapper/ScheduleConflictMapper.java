package com.dtached.admin.infrastructure.mapper;

import com.dtached.admin.api.response.ScheduleConflictDTO;
import com.dtached.event.application.service.ScheduleConflictService.ScheduleConflict;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

/**
 * Maps {@link ScheduleConflict} records to {@link ScheduleConflictDTO} for the
 * admin API. LocalDateTime is serialised as ISO-8601 string so the frontend can
 * render without importing a date library-specific format.
 */
@Mapper(componentModel = "spring")
public interface ScheduleConflictMapper {

    @Mapping(target = "overlapStart", expression = "java(conflict.overlapStart() != null ? conflict.overlapStart().toString() : null)")
    @Mapping(target = "overlapEnd", expression = "java(conflict.overlapEnd() != null ? conflict.overlapEnd().toString() : null)")
    @Mapping(target = "gameAId", expression = "java(conflict.gameAId())")
    @Mapping(target = "gameBId", expression = "java(conflict.gameBId())")
    @Mapping(target = "fieldId", expression = "java(conflict.fieldId())")
    ScheduleConflictDTO toDTO(ScheduleConflict conflict);

    List<ScheduleConflictDTO> toDTOList(List<ScheduleConflict> conflicts);
}
