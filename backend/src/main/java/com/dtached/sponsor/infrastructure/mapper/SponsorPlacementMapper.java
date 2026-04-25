package com.dtached.sponsor.infrastructure.mapper;

import com.dtached.sponsor.api.dto.request.SponsorPlacementUpdateRequest;
import com.dtached.sponsor.api.dto.response.PublicSponsorResponse;
import com.dtached.sponsor.api.dto.response.SponsorPlacementResponse;
import com.dtached.sponsor.domain.entity.SponsorPlacement;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;

import java.util.List;

/**
 * MapStruct mapper between {@link SponsorPlacement} and its request/response
 * DTOs.
 *
 * <p>The admin {@link SponsorPlacementResponse} flattens the sponsor relation
 * (name, logo, website) onto the placement row so the UI can render a list
 * entry without a second round-trip. The public {@link PublicSponsorResponse}
 * is deliberately narrower — no click counts, no timestamps.
 *
 * <p>Entity construction from {@code SponsorPlacementCreateRequest} is done
 * in the service (it needs to resolve the sponsor + event entities from the
 * id fields), so there's no MapStruct {@code toEntity} here.
 *
 * <p>{@link #updateEntityFromRequest} uses
 * {@link NullValuePropertyMappingStrategy#IGNORE} so a PUT with a missing
 * (null) field leaves the existing value intact. {@code sponsor} and
 * {@code event} are ignored — changing the parent entities on an existing
 * placement is not supported in J.3.
 */
@Mapper(componentModel = "spring")
public interface SponsorPlacementMapper {

    @Mapping(target = "eventId", source = "event.id")
    @Mapping(target = "sponsorId", source = "sponsor.id")
    @Mapping(target = "sponsorName", source = "sponsor.name")
    @Mapping(target = "sponsorLogoUrl", source = "sponsor.logoUrl")
    @Mapping(target = "sponsorWebsiteUrl", source = "sponsor.websiteUrl")
    SponsorPlacementResponse toResponse(SponsorPlacement p);

    List<SponsorPlacementResponse> toResponseList(List<SponsorPlacement> placements);

    @Mapping(target = "placementId", source = "id")
    @Mapping(target = "name", source = "sponsor.name")
    @Mapping(target = "logoUrl", source = "sponsor.logoUrl")
    @Mapping(target = "websiteUrl", source = "sponsor.websiteUrl")
    PublicSponsorResponse toPublicResponse(SponsorPlacement p);

    List<PublicSponsorResponse> toPublicResponseList(List<SponsorPlacement> placements);

    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "sponsor", ignore = true)
    @Mapping(target = "event", ignore = true)
    @Mapping(target = "clickCount", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "deletedAt", ignore = true)
    void updateEntityFromRequest(SponsorPlacementUpdateRequest req,
                                 @MappingTarget SponsorPlacement entity);
}
