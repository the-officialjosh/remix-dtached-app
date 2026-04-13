package com.dtached.dtached.model;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "coach_division_scope",
       uniqueConstraints = @UniqueConstraint(columnNames = {"team_staff_id", "division_id"}))
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class CoachDivisionScope {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "team_staff_id", nullable = false)
    private TeamStaff teamStaff;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "division_id", nullable = false)
    private TeamDivision division;
}
