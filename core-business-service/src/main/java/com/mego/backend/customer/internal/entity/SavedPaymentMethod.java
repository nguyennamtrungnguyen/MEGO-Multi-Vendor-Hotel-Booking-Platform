package com.mego.backend.customer.internal.entity;

import com.mego.backend.shared.persistence.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(
        name = "customer_saved_payment_methods",
        indexes = @Index(name = "idx_spm_user", columnList = "user_id")
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SavedPaymentMethod extends BaseEntity {

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "brand", nullable = false, length = 50)
    private String brand;

    @Column(name = "last4", nullable = false, length = 10)
    private String last4;

    @Column(name = "holder_name", nullable = false, length = 150)
    private String holderName;

    @Column(name = "expiry", nullable = false, length = 10)
    private String expiry;

    @Builder.Default
    @Column(name = "is_default", nullable = false)
    private boolean isDefault = false;

    @Column(name = "pending_booking_id", length = 100)
    private String pendingBookingId;
}

