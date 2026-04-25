package com.dtached.player.infrastructure.mapper;

import com.dtached.player.api.response.ProfileReviewResponse;
import com.dtached.player.domain.entity.Player;
import com.dtached.player.domain.entity.ProfileReview;
import org.mapstruct.AfterMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

import java.util.List;

/**
 * Maps {@link ProfileReview} → {@link ProfileReviewResponse} for the admin
 * queue and player self-status endpoints (issue #790).
 *
 * <p>Player-side fields (name, position, photo, team) are flattened so the
 * frontend table can render without a second hop.
 */
@Mapper(componentModel = "spring")
public abstract class ProfileReviewMapper {

    @Mapping(target = "playerId", source = "player.id")
    @Mapping(target = "playerName", ignore = true)
    @Mapping(target = "position", ignore = true)
    @Mapping(target = "schoolClub", ignore = true)
    @Mapping(target = "photoUrl", ignore = true)
    @Mapping(target = "teamName", ignore = true)
    @Mapping(target = "reviewedByEmail", ignore = true)
    public abstract ProfileReviewResponse toResponse(ProfileReview review);

    public abstract List<ProfileReviewResponse> toResponseList(List<ProfileReview> reviews);

    @AfterMapping
    protected void fillPlayerFields(ProfileReview review, @MappingTarget ProfileReviewResponse dto) {
        Player p = review.getPlayer();
        if (p != null) {
            dto.setPlayerName(p.getFullName());
            dto.setPosition(p.getPosition());
            dto.setSchoolClub(p.getSchoolClub());
            dto.setPhotoUrl(p.getPhotoUrl());
            dto.setTeamName(p.getTeam() != null ? p.getTeam().getName() : null);
        }
        if (review.getReviewedBy() != null) {
            dto.setReviewedByEmail(review.getReviewedBy().getEmail());
        }
    }
}
