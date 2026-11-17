package com.mego.backend.admin.internal.dto;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminPromotionRequest {
    private String code;
    private String name;
    private String tierBadge;
    private String scopeBadge;
    private String discountType; // percent, fixed
    private String discountDisplay;
    private String discountMaxDisplay;
    private String minSpendDisplay;
    private Integer usageLimit;
    private String budgetTotalDisplay;
    private String status; // active, scheduled, paused

    public int getUsageLimit() {
        return usageLimit != null ? usageLimit : 1000;
    }
}

