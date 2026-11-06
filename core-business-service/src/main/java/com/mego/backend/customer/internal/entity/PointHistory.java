package com.mego.backend.customer.internal.entity;

import com.mego.backend.shared.persistence.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(
        name = "customer_point_histories",
        indexes = @Index(name = "idx_point_user", columnList = "user_id")
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PointHistory extends BaseEntity {

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "points", nullable = false)
    private int points;

    @Column(name = "reason", nullable = false, length = 255)
    private String reason;

    @Column(name = "booking_code", length = 64)
    private String bookingCode;
}

