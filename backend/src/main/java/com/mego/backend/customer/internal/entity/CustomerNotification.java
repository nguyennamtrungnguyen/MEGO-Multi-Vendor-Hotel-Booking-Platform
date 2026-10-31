package com.mego.backend.customer.internal.entity;

import com.mego.backend.shared.persistence.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(
        name = "customer_notifications",
        indexes = {
                @Index(name = "idx_cn_user", columnList = "user_id"),
                @Index(name = "idx_cn_read", columnList = "is_read")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CustomerNotification extends BaseEntity {

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "content", columnDefinition = "TEXT")
    private String content;

    @Column(name = "time_label", length = 50)
    private String timeLabel;

    @Column(name = "type", length = 50)
    private String type;

    @Builder.Default
    @Column(name = "is_read", nullable = false)
    private boolean read = false;

    @Column(name = "to_url", length = 255)
    private String toUrl;
}

