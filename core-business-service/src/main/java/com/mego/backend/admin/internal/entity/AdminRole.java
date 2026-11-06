package com.mego.backend.admin.internal.entity;

import com.mego.backend.shared.persistence.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(
        name = "admin_roles",
        indexes = {
                @Index(name = "idx_admin_role_code", columnList = "code")
        },
        uniqueConstraints = @UniqueConstraint(name = "uq_admin_role_code", columnNames = "code")
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminRole extends BaseEntity {

    @Column(name = "code", nullable = false, length = 50)
    private String code;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "access_level", length = 50)
    private String accessLevel;

    @Column(name = "description", length = 500)
    private String description;

    @Builder.Default
    @Column(name = "user_count", nullable = false)
    private int userCount = 0;

    @Builder.Default
    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Builder.Default
    @Column(name = "is_system_root", nullable = false)
    private boolean systemRoot = false;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(
            name = "admin_role_permissions",
            joinColumns = @JoinColumn(name = "role_id")
    )
    @Column(name = "permission_code", length = 100)
    @Builder.Default
    private List<String> permissions = new ArrayList<>();
}

