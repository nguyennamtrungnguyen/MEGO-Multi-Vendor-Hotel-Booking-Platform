package com.mego.backend.partner.internal.dto;

import lombok.*;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PromotionStatsDto {
    private int total;
    private int running;
    private int totalRedemptions;
    private int bookingsWithCode;
    private BigDecimal revenueWithCode;
    private BigDecimal discountGiven;
}

