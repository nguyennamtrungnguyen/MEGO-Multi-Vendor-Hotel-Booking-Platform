package com.mego.backend.partner.internal.dto;

import lombok.*;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CancellationDto {
    private String requestedAt;
    private String reason;
    private String status;
    private BigDecimal penaltyAmount;
    private BigDecimal refundAmount;
    private String refundStatus;
    private String decidedAt;
    private String note;
}

