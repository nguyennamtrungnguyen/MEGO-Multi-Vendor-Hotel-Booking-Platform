package com.mego.backend.admin.internal.dto;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PayoutApprovalRequest {
    private String action; // approve, reject, reconcile
    private String reason;
    private String referenceCode;
}

