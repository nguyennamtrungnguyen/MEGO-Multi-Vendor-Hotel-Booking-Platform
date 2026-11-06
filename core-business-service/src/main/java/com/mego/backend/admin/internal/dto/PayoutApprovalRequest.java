package com.mego.backend.admin.internal.dto;

import lombok.*;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PayoutApprovalRequest {
    private String action; // approve, reject, reconcile
    private String reason;
    private String referenceCode;
    private BigDecimal amount;
    private String note;
}
