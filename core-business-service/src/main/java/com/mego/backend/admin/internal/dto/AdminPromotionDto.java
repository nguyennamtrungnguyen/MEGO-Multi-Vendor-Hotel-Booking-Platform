package com.mego.backend.admin.internal.dto;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminPromotionDto {
    private String id;
    private String code;
    private String name;
    private String tierBadge;
    private String scopeBadge;
    private String discountType; // percent, fixed
    private String discountDisplay;
    private String discountMaxDisplay;
    private String minSpendDisplay;
    private int usageCount;
    private int usageLimit;
    private double usagePercent;
    private String budgetUsedDisplay;
    private String budgetTotalDisplay;
    private String warningAlert;
    private String status; // active, scheduled, paused
}

