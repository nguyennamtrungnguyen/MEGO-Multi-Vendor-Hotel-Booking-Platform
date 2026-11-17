package com.mego.backend.payment.internal.entity;

import com.mego.backend.payment.internal.domain.NotificationRole;
import com.mego.backend.shared.persistence.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(
        name = "payment_notifications",
        indexes = {
                @Index(name = "idx_pay_notif_role_target_read_created", columnList = "role, target_id, is_read, created_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Notification extends BaseEntity {

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 20)
    private NotificationRole role;

    @Column(name = "target_id", nullable = false)
    private Long targetId;

    @Column(name = "type", nullable = false, length = 50)
    private String type;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "body", nullable = false, length = 1000)
    private String body;

    @Column(name = "booking_id")
    private Long bookingId;

    @Builder.Default
    @Column(name = "is_read", nullable = false)
    private boolean read = false;
}
