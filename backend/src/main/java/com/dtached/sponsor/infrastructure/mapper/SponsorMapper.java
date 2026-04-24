package com.dtached.sponsor.infrastructure.mapper;

import com.dtached.sponsor.api.dto.request.SponsorCreateRequest;
import com.dtached.sponsor.api.dto.request.SponsorUpdateRequest;
import com.dtached.sponsor.api.dto.response.SponsorResponse;
import com.dtached.sponsor.domain.entity.Sponsor;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;

import java.util.List;

/**
 * MapStruct mapper between {@link Sponsor} and sponsor request/response DTOs.
 *
 * <p>{@link #updateEntityFromRequest} uses
 * {@link NullValuePropertyMappingStrategy#IGNORE} so a PUT with a missing
 * (null) field leaves the existing value intact — callers clear a field by
 * sending an empty string.
 */
@Mapper(componentModel = "spring")
public interface SponsorMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "deletedAt", ignore = true)
    Sponsor toEntity(SponsorCreateRequest req);

    SponsorResponse toResponse(Sponsor s);

    List<SponsorResponse> toResponseList(List<Sponsor> sponsors);

    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "deletedAt", ignore = true)
    void updateEntityFromRequest(SponsorUpdateRequest req, @MappingTarget Sponsor entity);
}
