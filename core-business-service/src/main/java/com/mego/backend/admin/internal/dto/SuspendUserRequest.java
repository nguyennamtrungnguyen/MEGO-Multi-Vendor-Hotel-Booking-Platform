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
    @Builder.Default
    private Boolean sendNotification = true;
    @Builder.Default
    private Boolean writeAuditLog = true;

    public boolean isSendNotification() {
        return !Boolean.FALSE.equals(sendNotification);
    }

    public boolean isWriteAuditLog() {
        return !Boolean.FALSE.equals(writeAuditLog);
    }
}

