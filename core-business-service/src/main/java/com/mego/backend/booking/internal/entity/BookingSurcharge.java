package com.mego.backend.booking.internal.entity;

import com.mego.backend.shared.persistence.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(
        name = "booking_surcharges",
        indexes = {
                @Index(name = "idx_bs_booking", columnList = "booking_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BookingSurcharge extends BaseEntity {

    @Column(name = "booking_id", nullable = false)
    private Long bookingId;

    @Column(name = "type", nullable = false, length = 50)
    private String type; // MINIBAR, LAUNDRY, LATE_CHECKOUT, EXTRA_BED, OTHER

    @Column(name = "description", length = 255)
    private String description;

    @Column(name = "amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal amount;
}

