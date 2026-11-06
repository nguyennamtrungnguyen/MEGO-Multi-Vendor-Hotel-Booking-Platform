package com.mego.backend.partner.internal.dto;

import lombok.*;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HotelPolicyDto {
    private String checkInFrom;
    private String checkInUntil;
    private String checkOutUntil;
    private Integer freeCancelBeforeHours;
    private BigDecimal cancellationFeePercent;
    private boolean refundable;
    private boolean allowPayAtHotel;
    private boolean requireManualCancelApproval;
    private String childPolicy;
    private String petPolicy;
    private String otherRules;
}

