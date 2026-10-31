package com.mego.backend.partner.internal.dto;

import lombok.*;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RevenueTransactionDto {
    private Long bookingId;
    private String bookingCode;
    private String guestName;
    private Long roomTypeId;
    private String roomTypeName;
    private String kind; // STAY, NO_SHOW, CANCELLATION_FEE
    private String recognizedOn; // yyyy-MM-dd
    private int nights;
    private String paymentMethod;
    private BigDecimal grossAmount;
    private BigDecimal discountAmount;
    private BigDecimal surchargeAmount;
    private BigDecimal commissionAmount;
    private BigDecimal netAmount;
    private BigDecimal collectedByMego;
    private String settlementStatus; // PENDING, SETTLED
    private String settlesOn; // yyyy-MM-dd
}

