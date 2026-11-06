package com.mego.backend.payment.internal.entity;

import com.mego.backend.payment.internal.domain.PayoutStatus;
import com.mego.backend.shared.persistence.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "payment_payouts",
        indexes = {
                @Index(name = "idx_payout_partner", columnList = "partner_profile_id"),
                @Index(name = "idx_payout_code", columnList = "code"),
                @Index(name = "idx_payout_status", columnList = "status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Payout extends BaseEntity {

    @Column(name = "code", nullable = false, unique = true, length = 50)
    private String code;

    @Column(name = "partner_profile_id", nullable = false)
    private Long partnerProfileId;

    @Column(name = "amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private PayoutStatus status = PayoutStatus.PENDING;

    @Column(name = "requested_at")
    private LocalDateTime requestedAt;

    @Column(name = "processed_at")
    private LocalDateTime processedAt;

    @Column(name = "bank_name", length = 100)
    private String bankName;

    @Column(name = "bank_account_masked", length = 50)
    private String bankAccountMasked;

    @Column(name = "account_holder", length = 150)
    private String accountHolder;

    @Column(name = "note", length = 500)
    private String note;

    @Column(name = "reference_code", length = 100)
    private String referenceCode;

    @Column(name = "reject_reason", length = 500)
    private String rejectReason;
}

