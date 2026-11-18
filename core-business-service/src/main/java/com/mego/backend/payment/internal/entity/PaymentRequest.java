package com.mego.backend.payment.internal.entity;

import com.mego.backend.payment.internal.domain.PaymentRequestStatus;
import com.mego.backend.shared.persistence.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "payment_requests",
        indexes = {
                @Index(name = "idx_pay_req_hotel_status_created", columnList = "hotel_id, status, created_at"),
                @Index(name = "idx_pay_req_booking", columnList = "booking_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PaymentRequest extends BaseEntity {

    @Column(name = "booking_id", nullable = false)
    private Long bookingId;

    @Column(name = "hotel_id", nullable = false)
    private Long hotelId;

    @Column(name = "amount", nullable = false)
    private Long amount;

    @Column(name = "transfer_content", nullable = false, length = 64)
    private String transferContent;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private PaymentRequestStatus status;

    @Column(name = "respond_by", nullable = false)
    private LocalDateTime respondBy;

    @Column(name = "responded_at")
    private LocalDateTime respondedAt;

    @Column(name = "reject_reason", length = 500)
    private String rejectReason;

    @Column(name = "responded_by")
    private Long respondedBy;
}
