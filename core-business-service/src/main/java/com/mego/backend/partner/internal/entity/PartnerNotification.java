package com.mego.backend.partner.internal.entity;

import com.mego.backend.shared.persistence.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "partner_notifications",
        indexes = {
                @Index(name = "idx_pn_partner", columnList = "partner_profile_id"),
                @Index(name = "idx_pn_hotel", columnList = "hotel_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PartnerNotification extends BaseEntity {

    @Column(name = "partner_profile_id", nullable = false)
    private Long partnerProfileId;

    @Column(name = "hotel_id")
    private Long hotelId;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "time_label", length = 50)
    private String timeLabel;

    @Builder.Default
    @Column(name = "is_read", nullable = false)
    private boolean read = false;

    @Column(name = "to_url", length = 255)
    private String toUrl;
}

