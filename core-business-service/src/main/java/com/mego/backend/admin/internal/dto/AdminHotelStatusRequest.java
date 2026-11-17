package com.mego.backend.admin.internal.dto;

import lombok.*;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminHotelStatusRequest {
    /** APPROVED (hoặc live), NEEDS_REVISION (hoặc suspended), REJECTED, PENDING */
    private String status;
    private String reason;
    private String note;
    private List<String> revisionItems;

    public String getEffectiveReason() {
        if (reason != null && !reason.trim().isEmpty()) return reason.trim();
        if (note != null && !note.trim().isEmpty()) return note.trim();
        return null;
    }
}
