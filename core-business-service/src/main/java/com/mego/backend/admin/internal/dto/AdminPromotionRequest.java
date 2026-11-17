package com.mego.backend.admin.internal.dto;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminPromotionRequest {
    private String code;
    private String name;
    private String description;
    private String tierBadge;
    private String scopeBadge;
    private String discountType; // percent, fixed
    private BigDecimal discountValue;
    private BigDecimal maxDiscount;
    private BigDecimal minOrderAmount;
    private Integer minNights;
    private Integer usageLimit;
    private BigDecimal budgetTotal;
    private String discountDisplay;
    private String discountMaxDisplay;
    private String minSpendDisplay;
    private String budgetTotalDisplay;
    private String status; // active, scheduled, paused
    private LocalDate startDate;
    private LocalDate endDate;
    private String targetAudience;
    private String accommodationType;

    public int getUsageLimit() {
        return usageLimit != null ? usageLimit : 1000;
    }
}

