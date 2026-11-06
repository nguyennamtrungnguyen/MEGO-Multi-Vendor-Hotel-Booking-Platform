package com.mego.backend.partner.internal.entity;

import com.mego.backend.shared.persistence.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(
        name = "support_tickets",
        indexes = {
                @Index(name = "idx_st_partner", columnList = "partner_profile_id"),
                @Index(name = "idx_st_hotel", columnList = "hotel_id"),
                @Index(name = "idx_st_code", columnList = "code"),
                @Index(name = "idx_st_status", columnList = "status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportTicket extends BaseEntity {

    @Column(name = "code", nullable = false, unique = true, length = 50)
    private String code;

    @Column(name = "partner_profile_id", nullable = false)
    private Long partnerProfileId;

    @Column(name = "hotel_id")
    private Long hotelId;

    @Column(name = "category", nullable = false, length = 50)
    private String category;

    @Column(name = "priority", nullable = false, length = 20)
    private String priority;

    @Column(name = "subject", nullable = false, length = 255)
    private String subject;

    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private String status = "OPEN";

    @Column(name = "sla_due_at")
    private LocalDateTime slaDueAt;

    @Column(name = "first_response_at")
    private LocalDateTime firstResponseAt;

    @Column(name = "closed_at")
    private LocalDateTime closedAt;

    @Column(name = "assignee_name", length = 100)
    private String assigneeName;

    @Column(name = "assignee_team", length = 100)
    private String assigneeTeam;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(
            name = "support_ticket_related_bookings",
            joinColumns = @JoinColumn(name = "ticket_id")
    )
    @Column(name = "booking_code", length = 50)
    @Builder.Default
    private List<String> relatedBookingCodes = new ArrayList<>();
}

