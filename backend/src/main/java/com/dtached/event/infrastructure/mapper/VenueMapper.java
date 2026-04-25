package com.dtached.event.infrastructure.mapper;

import com.dtached.event.api.request.VenueCreateRequest;
import com.dtached.event.api.request.VenueUpdateRequest;
import com.dtached.event.api.response.VenueResponse;
import com.dtached.event.domain.entity.Venue;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;

/**
 * MapStruct mapper between {@link Venue} and venue request/response DTOs.
 * {@code fieldCount} is set by the service layer (not MapStruct) since it
 * comes from a separate repository aggregation query.
 */
@Mapper(componentModel = "spring")
public interface VenueMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "deletedAt", ignore = true)
    Venue toEntity(VenueCreateRequest req);

    @Mapping(target = "fieldCount", constant = "0L")
    VenueResponse toResponse(Venue v);

    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "deletedAt", ignore = true)
    void updateEntityFromRequest(VenueUpdateRequest req, @MappingTarget Venue entity);
}
