package com.dtached.sponsor.infrastructure.mapper;

import com.dtached.sponsor.api.dto.response.SponsorSlotConfigResponse;
import com.dtached.sponsor.domain.entity.SponsorSlotConfig;
import org.mapstruct.Mapper;

import java.util.List;

/**
 * MapStruct mapper from {@link SponsorSlotConfig} to its response DTO.
 * Only a one-way mapping is exposed — config rows are seeded by the V120
 * migration and only ever {@code UPDATE}d via the dedicated PATCH method
 * on the service.
 */
@Mapper(componentModel = "spring")
public interface SponsorSlotConfigMapper {

    SponsorSlotConfigResponse toResponse(SponsorSlotConfig entity);

    List<SponsorSlotConfigResponse> toResponseList(List<SponsorSlotConfig> entities);
}
