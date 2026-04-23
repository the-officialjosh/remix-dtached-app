package com.dtached.uniform.domain.entity;

import com.dtached.auth.domain.entity.User;
import com.dtached.payment.domain.entity.Payment;
import com.dtached.shared.domain.entity.SoftDeletableEntity;
import com.dtached.team.domain.entity.Team;
import com.dtached.uniform.domain.enums.DesignPath;
import com.dtached.uniform.domain.enums.UniformRequestStatus;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.SQLRestriction;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "uniform_requests")
@SQLRestriction("deleted_at IS NULL")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@SuperBuilder
@EqualsAndHashCode(callSuper = false, of = "id")
public class UniformRequest extends SoftDeletableEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "team_id", nullable = false)
    private Team team;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "submitted_by_user_id")
    private User submittedBy;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private UniformRequestStatus status = UniformRequestStatus.DRAFT;

    @Column(name = "needed_by_date")
    private LocalDate neededByDate;

    @Column(name = "first_event_date")
    private LocalDate firstEventDate;

    @Column(name = "shipping_street") private String shippingStreet;
    @Column(name = "shipping_apt")    private String shippingApt;
    @Column(name = "shipping_city")   private String shippingCity;
    @Column(name = "shipping_province") private String shippingProvince;
    @Column(name = "shipping_postal") private String shippingPostal;

    @Enumerated(EnumType.STRING)
    @Column(name = "design_path")
    private DesignPath designPath;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "uniform_template_id")
    private UniformTemplate uniformTemplate;

    @Column(name = "primary_color")   private String primaryColor;
    @Column(name = "secondary_color") private String secondaryColor;
    @Column(name = "logo_override_url") private String logoOverrideUrl;

    @Column(name = "font_choice")     private String fontChoice;
    @Column(name = "names_on_back", nullable = false)
    @Builder.Default
    private Boolean namesOnBack = Boolean.FALSE;

    @Column(name = "design_notes", columnDefinition = "TEXT")
    private String designNotes;

    @Column(name = "quote_amount_cents")
    private Integer quoteAmountCents;

    @Column(name = "quote_currency", nullable = false)
    @Builder.Default
    private String quoteCurrency = "CAD";

    @Column(name = "quote_notes", columnDefinition = "TEXT")
    private String quoteNotes;

    @Column(name = "quoted_at")
    private LocalDateTime quotedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "quoted_by_user_id")
    private User quotedBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "payment_id")
    private Payment payment;

    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;

    @OneToMany(mappedBy = "uniformRequest", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<UniformRequestRosterItem> roster = new ArrayList<>();

    @OneToMany(mappedBy = "uniformRequest", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<UniformRequestFile> files = new ArrayList<>();

    @OneToMany(mappedBy = "uniformRequest", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<UniformRequestStatusEvent> statusEvents = new ArrayList<>();
}
