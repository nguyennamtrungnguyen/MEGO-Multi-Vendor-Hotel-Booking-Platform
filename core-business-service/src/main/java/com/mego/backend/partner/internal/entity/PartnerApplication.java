package com.mego.backend.partner.internal.entity;

import com.mego.backend.partner.internal.domain.PartnerApprovalStatus;
import com.mego.backend.shared.persistence.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "partner_applications",
        indexes = {
                @Index(name = "idx_papp_code", columnList = "code"),
                @Index(name = "idx_papp_email", columnList = "email"),
                @Index(name = "idx_papp_status", columnList = "status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PartnerApplication extends BaseEntity {

    @Column(name = "code", nullable = false, unique = true, length = 50)
    private String code;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "representative_name", nullable = false, length = 150)
    private String representativeName;

    @Column(name = "email", nullable = false, length = 255)
    private String email;

    @Column(name = "property_name", nullable = false, length = 255)
    private String propertyName;

    @Column(name = "hotel_category", length = 50)
    private String hotelCategory;

    @Column(name = "total_rooms")
    private int totalRooms;

    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;

    @Column(name = "sla_due_at")
    private LocalDateTime slaDueAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private PartnerApprovalStatus status = PartnerApprovalStatus.PENDING;

    @Column(name = "reject_reason", length = 1000)
    private String rejectReason;

    @Column(name = "form_snapshot", columnDefinition = "TEXT")
    private String formSnapshot;

    @Column(name = "documents_json", columnDefinition = "TEXT")
    private String documentsJson;
}

