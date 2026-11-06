package com.mego.backend.admin.internal.dto;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SuspendUserRequest {
    private String reason;
    private String note;
    private String duration; // 7_days, 30_days, permanent
    private boolean sendNotification;
    private boolean writeAuditLog;
}

