package com.dtached.dtached.mapper;

import com.dtached.dtached.dto.CoachApplicationSummaryDTO;
import com.dtached.dtached.model.CoachApplication;
import org.mapstruct.*;

@Mapper(componentModel = "spring")
public interface CoachApplicationMapper {

    @Mapping(target = "teamName", expression = "java(app.getTeamName() != null ? app.getTeamName() : \"\")")
    @Mapping(target = "adminNotes", expression = "java(app.getAdminNotes() != null ? app.getAdminNotes() : \"\")")
    @Mapping(target = "createdAt", expression = "java(app.getCreatedAt() != null ? app.getCreatedAt().toString() : null)")
    CoachApplicationSummaryDTO toSummaryDTO(CoachApplication app);
}
