package com.mego.backend.admin.internal.dto;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminPromotionDto {
    private String id;
    private String code;
    private String name;
    private String description;
    private String tierBadge;
    private String scopeBadge;
    private String scope;
    private String discountType; // percent, fixed
    private BigDecimal discountValue;
    private BigDecimal maxDiscount;
    private BigDecimal minOrderAmount;
    private int minNights;
    private String discountDisplay;
    private String discountMaxDisplay;
    private String minSpendDisplay;
    private int usageCount;
    private int usageLimit;
    private double usagePercent;
    private BigDecimal budgetTotal;
    private BigDecimal budgetUsed;
    private String budgetUsedDisplay;
    private String budgetTotalDisplay;
    private String warningAlert;
    private String status; // active, scheduled, paused, expired
    private boolean active;
    private LocalDate startDate;
    private LocalDate endDate;
    private String targetAudience;
    private String accommodationType;
    private String createdAt;
}

