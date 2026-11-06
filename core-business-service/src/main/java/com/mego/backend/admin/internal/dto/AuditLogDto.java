package com.mego.backend.admin.internal.dto;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuditLogDto {
    private String id;
    private String timestamp;
    private String adminName;
    private String action;
    private String targetType; // User, Partner, Role, Financial, System, Hotel
    private String targetId;
    private String details;
    private String ipAddress;
    private String status; // success, warning, denied
}

