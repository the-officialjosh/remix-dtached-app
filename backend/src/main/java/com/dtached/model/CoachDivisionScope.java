package com.dtached.model;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

@Entity
@Table(name = "coach_division_scope",
       uniqueConstraints = @UniqueConstraint(columnNames = {"team_staff_id", "division_id"}))
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@SuperBuilder
public class CoachDivisionScope extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "team_staff_id", nullable = false)
    private TeamStaff teamStaff;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "division_id", nullable = false)
    private TeamDivision division;
}
