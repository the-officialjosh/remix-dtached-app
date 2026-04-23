package com.dtached.uniform.domain.entity;

import com.dtached.auth.domain.entity.User;
import com.dtached.shared.domain.entity.BaseEntity;
import com.dtached.uniform.domain.enums.UniformRequestStatus;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

@Entity
@Table(name = "uniform_request_status_events")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@SuperBuilder
@EqualsAndHashCode(callSuper = false, of = "id")
public class UniformRequestStatusEvent extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "uniform_request_id", nullable = false)
    private UniformRequest uniformRequest;

    @Enumerated(EnumType.STRING)
    @Column(name = "from_status")
    private UniformRequestStatus fromStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "to_status", nullable = false)
    private UniformRequestStatus toStatus;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "changed_by_user_id")
    private User changedBy;

    @Column(columnDefinition = "TEXT")
    private String note;
}
