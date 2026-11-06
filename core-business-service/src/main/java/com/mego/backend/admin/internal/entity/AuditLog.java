package com.mego.backend.admin.internal.entity;

import com.mego.backend.shared.persistence.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "admin_audit_logs",
        indexes = {
                @Index(name = "idx_audit_admin", columnList = "admin_name"),
                @Index(name = "idx_audit_target", columnList = "target_type, target_id"),
                @Index(name = "idx_audit_time", columnList = "log_time")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuditLog extends BaseEntity {

    @Column(name = "log_time", nullable = false)
    private LocalDateTime logTime;

    @Column(name = "admin_name", nullable = false, length = 150)
    private String adminName;

    @Column(name = "action", nullable = false, length = 255)
    private String action;

    @Column(name = "target_type", nullable = false, length = 50)
    private String targetType; // User, Partner, Role, Financial, System, Hotel

    @Column(name = "target_id", length = 100)
    private String targetId;

    @Column(name = "details", columnDefinition = "TEXT")
    private String details;

    @Column(name = "ip_address", length = 50)
    private String ipAddress;

    @Column(name = "status", nullable = false, length = 20)
    @Builder.Default
    private String status = "success"; // success, warning, denied
}

