package com.dtached.event.infrastructure.mapper;

import com.dtached.event.api.request.FieldVenueUpdateRequest;
import com.dtached.event.api.response.FieldVenueResponse;
import com.dtached.event.domain.entity.Field;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;

/**
 * MapStruct mapper for venue-scoped {@link Field}s. Distinct from any
 * legacy event-scoped Field mapping so we don't break older callers.
 *
 * <p>Creation is done by the service (it has to look up the parent
 * {@link com.dtached.event.domain.entity.Venue} reference) so this mapper
 * only owns the response and update-merge sides.
 */
@Mapper(componentModel = "spring")
public interface FieldVenueMapper {

    @Mapping(target = "venueId", source = "venue.id")
    FieldVenueResponse toResponse(Field f);

    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "venue", ignore = true)
    @Mapping(target = "event", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "deletedAt", ignore = true)
    @Mapping(target = "lastConditionUpdateAt", ignore = true)
    @Mapping(target = "gpsLat", ignore = true)
    @Mapping(target = "gpsLng", ignore = true)
    @Mapping(target = "location", ignore = true)
    @Mapping(target = "status", ignore = true)
    void updateEntityFromRequest(FieldVenueUpdateRequest req, @MappingTarget Field entity);
}
