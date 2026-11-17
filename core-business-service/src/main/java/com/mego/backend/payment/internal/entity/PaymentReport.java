package com.mego.backend.payment.internal.entity;

import com.mego.backend.payment.internal.domain.PaymentReportResolution;
import com.mego.backend.payment.internal.domain.PaymentReportStatus;
import com.mego.backend.shared.persistence.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "payment_reports",
        indexes = {
                @Index(name = "idx_pay_rep_hotel_status_created", columnList = "hotel_id, status, created_at"),
                @Index(name = "idx_pay_rep_booking_status", columnList = "booking_id, status"),
                @Index(name = "idx_pay_rep_customer", columnList = "customer_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PaymentReport extends BaseEntity {

    @Column(name = "booking_id", nullable = false)
    private Long bookingId;

    @Column(name = "hotel_id", nullable = false)
    private Long hotelId;

    @Column(name = "customer_id", nullable = false)
    private Long customerId;

    @Column(name = "description", nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(name = "evidence_url", length = 1000)
    private String evidenceUrl;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private PaymentReportStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "resolution", length = 30)
    private PaymentReportResolution resolution;

    @Column(name = "conclusion", length = 1000)
    private String conclusion;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @Column(name = "resolved_by")
    private Long resolvedBy;
}
