package com.dtached.player.domain.entity;

import com.dtached.shared.domain.entity.BaseEntity;

import com.dtached.shared.domain.enums.DivisionAssignmentStatus;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import com.dtached.auth.domain.entity.User;
import com.dtached.team.domain.entity.TeamDivision;

@Entity
@Table(name = "player_division_assignments",
       uniqueConstraints = @UniqueConstraint(columnNames = {"player_id", "division_id"}))
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@SuperBuilder
public class PlayerDivisionAssignment extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "player_id", nullable = false)
    private Player player;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "division_id", nullable = false)
    private TeamDivision division;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private DivisionAssignmentStatus status = DivisionAssignmentStatus.PENDING;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "approved_by_user_id")
    private User approvedBy;

    /**
     * Activate this division assignment following membership approval.
     *
     * <p>Transitions {@code status} from {@link DivisionAssignmentStatus#PENDING} to
     * {@link DivisionAssignmentStatus#ACTIVE} and records the approving user.
     * Centralizing both mutations here ensures the approver reference is never
     * accidentally omitted — prior to this, the two setters were called in sequence
     * inside {@link com.dtached.team.application.service.PlayerMembershipService#approvePlayerMembership}
     * and could diverge independently.
     *
     * @param approvedBy the user performing the approval; must not be {@code null}
     * @throws IllegalStateException    if the assignment is not currently in
     *                                   {@link DivisionAssignmentStatus#PENDING} status
     * @throws IllegalArgumentException if {@code approvedBy} is {@code null}
     */
    public void activate(User approvedBy) {
        if (approvedBy == null) {
            throw new IllegalArgumentException("approvedBy must not be null");
        }
        if (this.status != DivisionAssignmentStatus.PENDING) {
            throw new IllegalStateException(
                    "Cannot activate assignment with status " + this.status + "; expected PENDING");
        }
        this.status = DivisionAssignmentStatus.ACTIVE;
        this.approvedBy = approvedBy;
    }
}
