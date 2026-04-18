package com.dtached.team.api.response;

import com.dtached.team.domain.entity.TeamOnboardingRequest;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * DTO for team onboarding requests in admin view.
 * Flattens the nested provisionedTeam relation.
 */
@Data
@Builder
public class TeamOnboardingRequestDTO {
    private Long id;
    private String teamName;
    private String coachFirstName;
    private String coachLastName;
    private String coachEmail;
    private String coachPhone;
    private String city;
    private String provinceState;
    private String division;
    private String type;
    private Integer requestedManagerCount;
    private String managerDetails;
    private String notes;
    private String eventInterest;
    private String status;
    private String adminNotes;
    private LocalDateTime createdAt;
    private LocalDateTime reviewedAt;
    private Long provisionedTeamId;
    private String provisionedTeamName;

    public static TeamOnboardingRequestDTO from(TeamOnboardingRequest r) {
        var b = TeamOnboardingRequestDTO.builder()
                .id(r.getId())
                .teamName(r.getTeamName())
                .coachFirstName(r.getCoachFirstName())
                .coachLastName(r.getCoachLastName())
                .coachEmail(r.getCoachEmail())
                .coachPhone(r.getCoachPhone())
                .city(r.getCity())
                .provinceState(r.getProvinceState())
                .division(r.getDivision())
                .type(r.getType())
                .requestedManagerCount(r.getRequestedManagerCount())
                .managerDetails(r.getManagerDetails())
                .notes(r.getNotes())
                .eventInterest(r.getEventInterest())
                .status(r.getStatus())
                .adminNotes(r.getAdminNotes())
                .createdAt(r.getCreatedAt())
                .reviewedAt(r.getReviewedAt());

        if (r.getProvisionedTeam() != null) {
            b.provisionedTeamId(r.getProvisionedTeam().getId())
             .provisionedTeamName(r.getProvisionedTeam().getName());
        }
        return b.build();
    }
}
